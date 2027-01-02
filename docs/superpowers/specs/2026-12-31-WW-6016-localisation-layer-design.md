# A new localisation layer

- **Date:** 2026-12-31
- **Ticket:** [WW-6016](https://issues.apache.org/jira/browse/WW-6016)
- **Builds on:** the message template layer of [WW-6003](https://issues.apache.org/jira/browse/WW-6003) (`org.apache.struts2.text.template`)
- **Status:** design, not yet approved

Items marked **(proposal)** were put forward during the design discussion and not explicitly confirmed. Everything else was decided.

## 1. Intent

A Struts application needs one thing from this layer: to show a text in the language of the request. Labels, messages, validation errors, conversion errors and the formats of dates and numbers all come down to "find the text for this key and this locale, and fill in these values".

Today that job is spread over two layers of interfaces with twenty-two methods between them, three provider classes that each implement the same nine overloads, and helper classes that exist to cover gaps in the others. WW-5952 and WW-6015 corrected the rule for a key that has no message in one class after another.

This design does not rearrange that layer. It describes a new mechanism, designed from what the framework and applications need. An application uses either the existing text providers or the new layer, chosen by one setting, and the new layer can replace the existing one in a later major version. Deprecating or removing the existing layer is not part of this design.

Two ideas carry it:

- **One lookup.** A single service finds a message for a key within a scope. Its result says whether a message exists. The caller, not the lookup, decides what to show when none does.
- **A message is not a program.** A message text names the values it shows and may refer to other messages. It keeps the `${...}` notation of today, but what stands inside is a name or a reference, never an expression. The values are supplied by the caller, in code the developer wrote.

## 2. Goals, non-goals, anti-goals

**Goals**

- One implementation of the lookup and one place for the rule on a missing message.
- "No message for this key" is distinguishable from "the message renders as nothing".
- A message text can be written by a translator, or kept outside the application, without being able to run anything.
- Message bundles can be checked when the application starts: every locale uses the same argument names, every reference points to an existing key.
- An application chooses between the existing text providers and the new layer with one setting. The existing layer stays the default, and its behaviour does not change.
- After the switch, `getText(...)` in actions and pages keeps working and is answered by the new layer.
- Existing message files keep their format: the same `.properties` files.
- The default search is narrow and predictable: the chain of the application's action classes with their `package.properties` files, not the whole class hierarchy.

**Non-goals**

- Deprecating, adapting or removing `TextProvider`, `LocalizedTextProvider` and their implementations. A later design covers that.
- Changing how the locale of a request is chosen. The locale stays an input to this layer.
- A new file format for bundles.
- A tool that checks or migrates an application. Goals of the Struts Maven Plugin for that are [WW-6024](https://issues.apache.org/jira/browse/WW-6024) (section 9.4).
- Plural and select rules in the first step (section 6.4).

**Anti-goals**

- A lookup that reads the value stack or calls application getters while it searches.
- A second way to evaluate expressions.
- A convenience overload for every combination of arguments.

## 3. What the layer has to do

Derived from how texts are looked up in `core`, the plugins, the theme templates and the showcase application.

| Need | Today | In this design |
|---|---|---|
| Lookup from action code | `ActionSupport.getText(...)` | `Texts` (section 5.3) |
| Lookup from a page, with arguments | `%{getText('key', {args})}` | `Texts`, called from the page |
| `text` tag with its body as fallback | `Text` component | `Texts.textOr` |
| `key` on a form tag gives its label | `UIBean`, `Label` | `Texts.textOr` |
| `submit` and `reset` with `key` | the key is put into an expression string | `Texts.text`, no expression built |
| Label keys of list tags | `StrutsUtil.getText` | `Texts.text` |
| Validator message by key with parameters, or inline text | `ValidatorSupport` | `Messages.find`, else `Messages.inline` |
| Conversion error: by field, then by type, then general | `XWorkConverter` | three `find` calls, first present wins |
| Upload and token errors with a default | interceptors | `find`, else the default as inline text |
| Date and number format patterns | read as messages, so quotes in a pattern are lost | `Message.pattern()`, the text as written |
| Tiles `I18N:` attributes | `I18NAttributeEvaluator` | `Messages.find` |
| "Is this a key?" (bean validation) | `hasKey`, which renders the message | `find(...).isPresent()`, nothing rendered |
| Bundles of the action class and the application's action classes above it, and `package.properties` up their package trees | part of the default search | default `BundleSearch` |
| Bundles of other superclasses and of interfaces | part of the default search | the compatibility `BundleSearch`, on request |
| Global bundles and the framework's own messages | default search | default `BundleSearch` |
| A bundle named by `<s:i18n>` | pushed on the value stack as a provider | a place added to the scope |
| Reload in development mode | cache reset, with container-specific code | bundle snapshots rebuilt once per request |

**Not carried over (proposal).** Each is a behaviour of the current implementation that a lookup should not have, under any search:

- the search that turns `person.name` into a lookup in the bundle of `Person` by reading `person` from the value stack, because a lookup must not run application code;
- `ResourceBundle` objects handed to pages;
- providers that are `Serializable`.

How many applications rely on the first is not known. The showcase application does not.

## 4. Principles

1. One operation has one implementation. The caller chooses the fallback.
2. A key is an identifier. It is never formatted and nothing in it is evaluated.
3. A value shown by a message is data. It is never read again as a pattern or as an expression.
4. A message text contains no expression language. It keeps the `${...}` notation, in which it can name arguments and refer to other messages.
5. Escaping for HTML or JavaScript is done by the place that writes the output.
6. Objects are immutable and built by the container. Nothing is reconfigured per call.
7. Caches are bounded, and a key that has no message is never cached.
8. A lookup has no side effects and does not touch the value stack.
9. Finding out whether a message exists does not render it.
10. The result does not depend on the default locale of the server.
11. The extension surface is small and named: two interfaces.

## 5. The mechanism

All types are new. Names follow the project's convention that a default implementation is called `Struts*`. Signatures are illustrative **(proposal)**.

### 5.1 Concepts

| Concept | Type | Role |
|---|---|---|
| The lookup service | `Messages` | API |
| A found message | `Message` | API |
| Where to look, and for which locale | `MessageScope` | API |
| What a page or an action calls | `Texts` | API |
| Where bundles are loaded from | `MessageSource` | SPI |
| In which order bundles are searched | `BundleSearch` | SPI |
| A loaded bundle | `MessageBundle` | SPI |

```java
public interface Messages {
    Optional<Message> find(String key, MessageScope scope);
    PreparedMessage inline(String text, Locale locale);
}

public interface Message extends PreparedMessage {
    String pattern();
    String bundle();
}

public record MessageScope(Locale locale, List<Place> places) {
    public sealed interface Place {
        record Owner(Class<?> type) implements Place { }
        record Bundle(String name) implements Place { }
    }
    public MessageScope within(Class<?> owner);
    public MessageScope within(String bundle);
}

public interface MessageSource {
    Optional<MessageBundle> load(String bundle, Locale locale);
}

public interface BundleSearch {
    List<String> bundleNames(MessageScope scope);
}
```

`PreparedMessage` is the existing type of the message template layer: parsed once, rendered with arguments, safe to share between threads.

### 5.2 The lookup

1. `BundleSearch` turns the scope into an ordered list of bundle names. It is a pure function of the scope.
2. `StrutsMessages` asks the `MessageSource` for each bundle in order and takes the first that contains the key.
3. An empty result means the key has no message. Nothing else does.

`Messages.inline` is for text that has no key: the default message of a validator, the body of a tag. It is parsed by the same rules as a message from a bundle.

### 5.3 What pages and actions call

```java
public final class Texts {
    public String text(String key);
    public String text(String key, Map<String, ?> arguments);
    public String textOr(String key, Map<String, ?> arguments, String fallback);
    public boolean has(String key);
}
```

- `text` is the one place that turns "no message" into the key, returned as written.
- `textOr` returns its fallback as written. The fallback is not parsed.
- There are four methods and no others. A method with a variable number of arguments is avoided on purpose: an expression in a page cannot call one reliably.
- `Texts` is bound to the current scope and is the only object of this layer a page can reach. It returns strings and booleans. `Messages`, scopes and bundles are never on the value stack.
- The page method is named `text`, so that `getText` keeps meaning the existing layer while both exist **(proposal)**.

### 5.4 The scope

The current scope lives in the `ActionContext`, next to the locale. The framework builds it for an action from the action class and, for a `ModelDriven` action, the model class.

`<s:i18n>` and the visitor validator add a place to the scope for the duration of their body and restore the previous scope afterwards. Nothing is pushed on the value stack for this.

A lookup outside a request, such as a mail job, builds a scope itself and calls `Messages` directly.

### 5.5 Search order

The default `StrutsBundleSearch` does not walk the whole class hierarchy. It looks in:

1. bundles added to the scope, nearest first;
2. the action class, then each superclass in turn for as long as it is an action class of the application, that is a class that implements `Action` and is not a class of the framework such as `ActionSupport`. For each of these classes the bundle of the class comes first, then `package.properties` of its package and of each package above it;
3. the model class of a `ModelDriven` action **(proposal)**;
4. the bundles of `struts.custom.i18n.resources`;
5. the framework's own messages.

So for `OrderAction extends ShopAction extends BaseAction extends ActionSupport` the bundles of `OrderAction`, `ShopAction` and `BaseAction` are searched, in that order, each followed by the `package.properties` files of its package tree. Where a message is found does not depend on how deep the class sits, and no class outside the application's own action classes is read.

`package.properties` stays in the default because it is the usual way to share messages between the actions of a package. Within step 2 the order is today's, class bundle before package bundles, so that a message defined in both places resolves as it does now.

Bundles of interfaces, and of superclasses that are not action classes of the application, are not part of the default.

Two further policies are supplied:

- **compatible**: today's order, with every superclass and interface, for an application that switches before it has moved its files;
- **global only**: the bundles of `struts.custom.i18n.resources` and the framework's own messages.

An application selects one of the three, or supplies its own `BundleSearch`.

### 5.6 Caches and reload

- Loaded bundles are cached by name and locale, including the fact that a bundle does not exist. The cache is bounded, because the locale can come from the request.
- Parsed messages are cached by bundle, key and locale. Only messages that exist are cached.
- In development mode the bundle snapshots are rebuilt once per request.

## 6. The text of a message

### 6.1 Building blocks

A message text keeps the notation applications already use: `${...}` for a value, and `{0}` for a positional argument. What changes is what may stand inside `${...}`. It is no longer an expression. It is one of a small, fixed set of forms, and anything else is an error.

| Element | Example | Meaning |
|---|---|---|
| Named argument | `${name}` | the value the caller supplied under that name |
| Positional argument | `{0}`, `{1,number,#0.00}` | as in `java.text.MessageFormat`, unchanged |
| Message reference | `${getText('field.prefix')}` | the text of another message of the same scope |

```properties
range    = ${getText('field.prefix')} ${fieldName} must be between ${min} and ${max}
greeting = Welcome ${name}
```

Both lines are valid for the existing layer too. That is the point of keeping the notation: a message written for the existing layer works unchanged in the new one when it uses only these forms.

A message can use only the names it was given. An unknown name is an error that names the bundle and the key.

`${getText('key')}` is read as a reference, not called as a method: the key must be a quoted literal, and the layer resolves it itself, in the scope of the outer lookup. References are followed to a fixed depth and a cycle is an error.

Formatting a named argument, as `{0,number,#0.00}` does for a positional one, needs a spelling of its own **(proposal: `${price, number, #0.00}`)**.

### 6.2 Where the values come from

The caller supplies them:

- a validator supplies its own properties: `fieldName`, `min`, `max`, `minLength`, `maxLength`, `currentValue` and so on;
- an action or a page supplies a map, for example `text('greeting', #{'name': user.name})`. The expression that reads `user.name` is in the page, which the developer wrote, not in the message.

Positional arguments are supplied as a list, as today, and `{0}` keeps its meaning.

### 6.3 What this replaces

Today a message text may contain `${...}`, which is evaluated as an expression against the value stack. In the texts of this repository that form does four jobs:

| Job | Example today | In this design |
|---|---|---|
| A value the caller already has | `${min}` | the same text, read as a named argument |
| A value of the application | `${user.name}` | `${name}`, supplied by the caller |
| Another message | `${getText('prefix')}` | the same text, read as a message reference |
| Formatting | `${getText('format.money', {price})}` | a formatted argument |

A survey of this repository on 2026-12-31 (58 bundle files, 500 message entries in bundles, validator XML and validation annotations):

- no message in `src/main` contains `${...}` or `%{...}`, in the framework, the plugins or the showcase application;
- the framework's own messages use only `{0}`-style arguments;
- in tests, 82 expressions occur in those sources: 44 read a validator property, 36 read a property of the action, 2 pull in another message, none does anything else;
- no message mixes `${...}` with `{0}`, and no `choice` format occurs in a bundle.

The Javadoc of the validators shows `${getText(...)}` and `${min}` in examples, so applications are likely to use both. The repository cannot say how often.

### 6.4 Later steps

Plural and select rules, as ICU-style message formats have, fit the same model: they are elements attached to a named argument. They are not part of the first step **(proposal)**.

### 6.5 Existing bundles

The message template layer already parses a text into literal parts and expression parts, and its parser is chosen by a factory. The new text language is a second parser for the same structure. It accepts the forms of 6.1 inside `${...}` and refuses the rest.

That gives two modes per bundle, declared by its `MessageSource` **(proposal)**:

- **declarative** (default for the new layer): the forms of 6.1;
- **compatible**: any `${...}`, evaluated against the value stack as today, for bundles the developer wrote before and has not yet reviewed.

Because the notation is shared, moving a bundle from compatible to declarative is a matter of checking it, not of rewriting it. The check at start-up (open question 8) can list the messages of a bundle that use a form outside 6.1, which is the list of messages to change.

## 7. How the consumers use it

| Consumer | Call |
|---|---|
| `text` tag | `texts.textOr(key, arguments, body)`, then escaped by the tag |
| `submit` with `key` | `texts.text(key)` |
| Validator with a key | `texts.text(messageKey, validatorProperties)` |
| Validator with inline text | `messages.inline(defaultMessage, locale).render(...)` |
| Conversion error | `find(fieldKey, scope).or(() -> find(typeKey, scope)).or(() -> find(generalKey, scope))` |
| Date format | `find("struts.date.format", scope).map(Message::pattern)` |
| Action code | `texts.text("order.saved", Map.of("id", id))` |
| Page | `%{text('order.saved', #{'id': order.id})}` |
| Outside a request | `messages.find(key, scope).map(message -> message.render(...))` |

## 8. Expressions in pages

A page reaches this layer through `Texts` only. The framework registers `Texts` with the member access rules, as it does for the object that offers `getText` to pages today, so an application does not have to list it.

Because `Texts` returns only strings and booleans, an expression cannot walk from it to a bundle, a class or the service.

## 9. Choosing the layer

### 9.1 One setting

A constant selects the layer for the whole application **(proposal for the name: `struts.text.layer`, values `providers` and `messages`)**. `providers`, the existing layer, is the default, so an application that does not set it sees no change.

The choice is per application, not per action: tags, validators and interceptors of one request must agree on where a text comes from.

### 9.2 One seam inside the framework

The framework's own callers, that is the tags, the validators, conversion errors and the interceptors, ask one internal lookup for a text. Depending on the setting it is served

- by the existing text providers, with exactly today's calls and results, or
- by `Messages` and the current scope.

Without that seam every tag would carry two code paths. With it, the existing layer is not rebuilt on the new one and keeps its behaviour, including its rules for a key that has no message.

### 9.3 `getText` after the switch

With the new layer selected, the `TextProvider` an action gets from the `TextProviderFactory` is a bridge to `Messages`. `ActionSupport.getText(...)` and `getText(...)` in a page keep working and follow the rules of the new layer: a key with no message comes back as written, and nothing in a message is evaluated as an expression.

An application can therefore switch first and move its calls to `text(...)` later, or leave them.

The switch is a change of behaviour that an application opts into as a whole. What differs is listed by the check of 9.4 before the switch is made.

### 9.4 Checking and migrating an application

A goal of the Struts Maven Plugin can read a project and report what behaves differently under the new layer: messages that use a form outside section 6.1, bundles that only the compatible search finds, references to keys that do not exist, and the `getText` calls in pages. A second goal can make the mechanical changes. Both are the subject of [WW-6024](https://issues.apache.org/jira/browse/WW-6024).

### 9.5 What makes removing the existing layer hard

This belongs to the later design:

1. `getText(...)` in page expressions is found only at run time.
2. `ActionSupport` exposes the existing methods, and `ValidatorContext` extends `TextProvider`, so custom validators and plugins compile against them.
3. An application can replace the beans behind `struts.textProvider` and `struts.localizedTextProvider`. With the new layer selected those beans are not asked; the framework says so at start-up when it finds one **(proposal)**.

## 10. Open questions

1. **Default search.** Decided: the chain of the application's action classes, each with the `package.properties` files of its package tree (section 5.5). Still open: is the model class part of the default?
2. **Dropped searches.** Is it acceptable to leave out the `person.name` search under every policy? Should the framework log when an application would have been served by it?
3. **Broken message.** Does a message that cannot be parsed, or that names an unknown argument, fail with an error that names bundle and key, or log and show the key? The proposal is to fail.
4. **`<s:i18n>`.** Should a key missing from the named bundle be looked for in the bundles of the action? Today it is not; the scope model does it by default.
5. **Names.** Is `text` the method for pages and actions? What are the name and the values of the setting of section 9.1?
6. **Forms inside `${...}`.** Named argument and `getText('literal')` are decided. Is `${getText(name)}`, a reference whose key is the value of an argument, a third form? It occurs in the tests of this repository. How is a named argument formatted?
7. **Dotted names.** May an argument be a path such as `${user.name}` read from a supplied object, or only a plain name? A path reads a property of an application object while rendering.
8. **Checking at start.** Is a bundle check at start-up on by default, and does a failed check stop the application?
9. **Arguments of `Texts`.** The signatures in 5.3 take named arguments as a map. Positional arguments for `{0}` need a list. Is that a second pair of methods, or one argument type that carries both?

## 11. Related observations

Found while reading the existing layer for this design. Each needs its own check and, if confirmed, its own ticket:

- A date format read from a bundle goes through message formatting, so quotes in the pattern are lost: `yyyy-MM-dd'T'HH:mm` is used as `yyyy-MM-ddTHH:mm`.
- Bundles are loaded with the fallback to the default locale of the server, so a request for a locale that has no bundle can get the text of the server's locale before the base bundle.
- The `number` tag documents the key `struts.number.format` but reads it from the value stack, not from a bundle.
