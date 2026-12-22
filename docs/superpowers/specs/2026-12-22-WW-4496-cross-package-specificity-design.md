# WW-4496 Match Convention actions most-specific-first across Java packages

Fix version 7.6.0. A small change; follows on from WW-3784.

## Intent

WW-3784 orders annotated wildcard actions most-specific-first, but per `PackageConfig`, and Convention creates one
`PackageConfig` per Java package, parent package and namespace. `DefaultConfiguration.buildRuntimeConfiguration`
concatenates the packages that share a namespace, in `HashMap` order. With `{id}/edit` and `{id}/{slug}` in different
Java packages, the hash of the package name decides which one answers `/5/edit`. A probe with eight namespaces routed
six of them to the general action.

## Goals

- Within a namespace, Convention's own actions are matched most-specific-first whatever Java package they come from.

## Non-goals

- XML-defined actions keep their documented declaration order.
- `@Namespace("/dataset/")` (trailing slash, as in the ticket) is never selected by the mapper. Unchanged.
- Two Java packages declaring the same action name in one namespace: today's winner (last one merged) stays.
  Candidate for a separate ticket.
- No new constant.

## Approaches

1. **Sort when core merges the packages (picked).** Needs a small core change; handles every split.
2. **Convention orders its packages.** No core change, but packages stay contiguous, so it fails when two packages each
   hold a specific and a general pattern.
3. **Sort every action, XML included.** Simplest rule, but breaks the documented first-declared-wins order.

## Design

- `PackageConfig.Builder.reorderActionConfigs` also records its comparator on the `PackageConfig`. The copy constructor
  carries it. It is `transient` (the class is `Serializable`) and not part of `equals`/`hashCode`.
- When the runtime configuration is built, each namespace lists first the actions of packages without a comparator and
  all inherited actions, in today's order, then the own actions of packages with a comparator, sorted together.
  An action name already placed in the first group keeps that place.
- Packages are sorted together when they share the comparator instance. Convention already uses one instance per build.

## Consequences

- A wildcard inherited through `@ParentPackage` is matched before every Convention wildcard action in the namespace,
  including those of packages with another parent, where the hash used to decide. Some URLs that reached the Convention
  action will reach the inherited wildcard instead. Actions with a literal name are not affected: an exact match is
  tried first. The Breaking changes line must say this too.
- XML packages load before Convention, so XML patterns still match first.
- A third-party `PackageProvider` loaded after Convention now has its patterns matched before Convention's in a shared
  namespace. Nothing in this repository does that.
- An application that reaches a general action only because of hash order will now reach the specific one. This needs a
  Breaking changes line in the 7.6.0 Version Notes when the PR merges.
