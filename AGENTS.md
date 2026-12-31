# Daedalon model work

For ERYDON-family modelling, give each visible area one intended surface. Never add, increase, reapply or automatically “fix” z-fighting with tiny coordinate changes, face-normal offsets, staggered depths, recesses or render-time depth bias. This applies to new models, edits, imports and regeneration. Prefer shared meshes, polygon unions, clipping, removal of covered faces and fitted joins. Keep simple boxes where appropriate. Preserve intentional design depth, openings, glazing, material boundaries, UVs and lighting. Overlap checks must be read-only. If a safe geometric fix is unclear, report the exact conflict and leave the source unchanged.

For every new OBJ model, follow `docs/ADDING_OBJ_MODELS.md`. Reuse the shared
mesh, statue-profile, material-variant, generator, and test paths; do not create
per-material geometry or hand-copy generated assets. Add and validate one new
model as a pilot before activating the next batch.

## Model ownership

Oliver confirmed that the models he supplies for Daedalon, including future
models, are his own Meshy creations and may be included in the public Daedalon
repository. Record that provenance without asking for the same confirmation
again, unless he identifies a different source or conflicting evidence appears.
Preserve existing third-party licences and attribution notices; this confirmation
does not reclassify separately credited third-party assets.

## Mod versions and test JARs

Use exactly three numeric parts (`n.n.x`) for all mod versions, including tests. Never add a fourth number. Normally increment only the third (patch) number for a new version. Bump the patch once per push of new mod commits unless the owner specifies otherwise. A bump already included in that work counts.

For requested builds on the owner’s PC, use the local Collection guide for paths and checks. Routine validation and CI leave the live profile alone.

1. Check the remapped JAR’s ID, version, Minecraft target and dependencies. Archive every verified new JAR in `Erydon Files/JARs/Deadalon`. Preserve the outgoing JAR there before replacement. Verify each copy by SHA-256 and never overwrite a different build.
2. Install compatible test builds in CurseForge `1.20.1 v3/mods` by default with Minecraft closed, unless the owner requests a build only or another destination. Preserve other mods, worlds, settings and packs.
3. For installs, confirm exactly one active copy. Verify the archive and any installed copy against the build’s SHA-256. Then remove this task’s staging files and duplicate JARs in `build/libs`. Keep dependencies and unrelated outputs.

## Collection block options

For every new or revised adjustable block, follow the existing Collection controls in this mod's `options` package. Check the owning block's established interactions first.

- In Creative, aim and press **J** for the target's settings. Use the one shared, remappable Block options binding and show its actual bound key in the item tooltip. Register through `OptionsClient` and the local `OptionPolicy`. Keep each mod usable alone. Avoid a second key registration or a dependency on another Collection mod.
- J on an adjustable Oikos light edits that fitting. **Shift + J** opens the Oikos switch designer. Oikos may also open the designer on plain J if there is no editable target. Give the target's owner first refusal, including when several mods are loaded.
- Preserve normal right-click use with an empty hand or a non-matching item. Where a block grows, place a matching piece on a valid face to extend or thicken it. Shift + right-click with a block normally places separately. Respect existing exceptions such as multi-face panelling, and keep buckets, tools and off-hand actions available.
- Debug Stick left-click selects a setting, right-click changes it and Shift reverses the cycle. Offer only valid, player-controlled choices. Derive connections, joins and other automatic properties from the world. Check placement, removal and Axiom bulk edits for connected blocks.
- Use the live, rotatable model preview. Edit a draft only. Reset previews defaults, Cancel or Escape discards, and Apply sends the change. Resolve the owner of multi-block builds. Recheck Creative access, reach, loaded target, original state and valid choices on the server before updating the owner and affected neighbours. Preserve existing survival interactions.
- Use `FamilyUi` and the mod's bundled Cinzel font throughout the options UI, including headings, values, buttons, tooltips and editable fields. Measure styled text. Match ERYDON's Glacium panel, Portorium controls, Nerium preview and owner branding. Keep keyboard focus, glyph fallback and readable compact layouts independent of resource packs.
- Test key remapping, solo and combined routing, valid choices, cancel/reset/apply and stale edits. Check compact and large GUI scales with a font and widget override such as Conquest. Update player help and tests with any new option.
