# WW-5657: reduce cognitive complexity in XWorkConverter

## Intent

`XWorkConverter.convertValue` does five jobs in one body and is hard to read or change safely. SonarCloud
measures it at 34 against a limit of 15 (checked 2026-12-23). Split it without changing what it does.

## Current state

- The shared annotation pipeline (ticket item 1) already exists as `registerAnnotatedMember`.
  `processMethodAnnotations` and `processFieldAnnotations` are no longer reported.
- Still reported and handled here: S3776 on `convertValue`, S135 on `processClassLevelAnnotations`.
- S1192, the repeated log message, is no longer reported, but the three identical catch blocks behind it remain.

## Goals

- `convertValue` reads as: return early, resolve the bean property, find a converter, invoke it, report a failure.
- No S3776 or S135 issue open on the file.

## Non-goals

- Renaming the class: WW-5995, 8.0.0.
- Any change to a public or protected signature. `handleConversionException` keeps its unused `object`
  parameter (S1172) and `buildConverterMapping` keeps `throws Exception` (S112).
- Narrowing `catch (Throwable)` in `getConverter` (S1181). It turns a `NoClassDefFoundError` into a cached
  "no mapping".

## Approaches

1. **Private helpers in the same class (chosen).** Nothing visible to subclasses changes, and the diff stays in one file.
2. **A separate converter-resolver class.** Testable alone, but it needs `getConverter` and `lookup`, which
   subclasses can override, so it would have to call back into the converter.
3. **Only merge the catch blocks.** Smallest diff, but the lookup branches keep the method over the limit.

## Design

`convertValue` keeps the same-class early return, then uses:

- **Bean property resolution.** Returns the class and property name to look up. For a `CompoundRoot` target with
  a last accessed bean in the context, both come from the context; otherwise from the arguments.
- **Converter lookup**, first match wins: property-level on the resolved class, then the current property path
  on the last accessed bean class, then the class-level lookup.
- **Invocation.** The converter found, else the default converter, else `super.convertValue(value, toClass)`.
- **One catch block** around the invocation: debug log, `handleConversionException`, `NO_CONVERSION_POSSIBLE`.

`processClassLevelAnnotations` moves its loop body into a helper with early returns.

## Behaviour that must survive

- The property name taken from the context replaces the argument for everything after it: the path lookup, the
  converter call and the reported conversion error.
- Exceptions thrown while looking up a converter propagate. Only the invocation is inside the `try`.
- A null target skips the property-level lookup, and a null context skips the path lookup.
- `getConverter`, `lookup` and `handleConversionException` are still called, so subclass overrides keep working.

## Testing

- Before the refactor, add tests to `XWorkConverterTest` (JUnit 3 style) for any rule above that has no test yet.
  They must pass on the old code first.
- No existing test is modified. The full core suite passes.

## Left to the builder

Helper names, and how the resolved class and property are carried between helpers.
