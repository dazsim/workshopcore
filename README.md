# Workshop Core

A shared library for Workshopcraft mods. Ship it jar-in-jar inside the mods that use it so common code lives in one place.

Mod id: `workshopcore`. Version 1.0.0.

Targets: Minecraft 1.20.1 (Fabric, Forge), 1.21.1 (Fabric, NeoForge), 26.1.2, 26.2 and 26.3 (Fabric, NeoForge).

This is a library only. Do not put it in a mods folder on its own; bundle it as shown below. The 26.x Fabric artifact depends on Fabric API (do not jar-in-jar Fabric API).

`WorkshopCore` itself has no Minecraft or loader dependencies. The `compat` package is a version compatibility layer and depends on Minecraft.

## Public API

### WorkshopCore

Package `com.workshopcraft.workshopcore`.

- `MOD_ID` - the mod id, `"workshopcore"`
- `API_VERSION` - the API version string, currently `"1.0.0"`
- `isAtLeast(String version)` - true if this library's API version is greater than or equal to `version`. Compares the first three numeric parts (`major.minor.patch`). A suffix after `-` is ignored.

```java
if (WorkshopCore.isAtLeast("0.6.1")) {
    // safe to call 0.6.1 API
}
```

### Version compat layer

Package `com.workshopcraft.workshopcore.compat`, plus `com.workshopcraft.workshopcore.compat.client` for rendering. Use these types on every game version instead of version-specific Minecraft APIs.

#### Registration

Constructors that changed shape between versions:

```java
BlockEntityType<MyBe> type = Registration.blockEntity(MyBe::new, Set.of(MY_BLOCK));
RecipeSerializer<MyRecipe> serializer = Registration.serializer(MyRecipe.CODEC, MyRecipe.STREAM_CODEC);
```

On 1.20.1, `Registration.id(recipe)` / `Registration.withId(id, recipe)` keep recipe ids that the serializer reads from JSON or the network.

`Registration.blockEntity` takes `Registration.BlockEntityFactory`. If you already have a vanilla `BlockEntityType.BlockEntitySupplier`, call `Registration.blockEntitySupplier` instead. The method is named separately so `MyBe::new` is not ambiguous. On 26.x Fabric, Workshop Core ships an access widener so the vanilla `BlockEntityType` constructor is callable; NeoForge already opens it.

#### Saved data

`CodecSavedData` is the SavedData base class. `SavedDataType` holds the id, constructor, codec and data fixer. The id you pass is the storage key: on 26.x it is used as-is, on 1.21.1 and 1.20.1 it becomes `namespace_path`. Do not change an existing id if you need old world files to load.

```java
public class MyData extends CodecSavedData {
    public static final Codec<MyData> CODEC = ...;
    public static final SavedDataType<MyData> TYPE =
            new SavedDataType<>(new Identifier("mymod", "my_data"), MyData::new, CODEC, DataFixTypes.SAVED_DATA_COMMAND_STORAGE);

    public static MyData get(MinecraftServer server) {
        return TYPE.get(server); // overworld / server storage
    }

    public static MyData get(ServerLevel level) {
        return TYPE.get(level); // that level's storage
    }
}
```

#### Value input and output

`ValueInput` and `ValueOutput` are the stable save/load types. On 26.x they wrap the vanilla objects; on older versions they read and write a `CompoundTag`. Keys you pass are stored unchanged.

```java
protected void loadAdditional(ValueInput in) {
    ticks = in.getIntOr("Ticks", 0);
    in.read("Item", ItemStack.CODEC).ifPresent(s -> item = s);
}

protected void saveAdditional(ValueOutput out) {
    out.putInt("Ticks", ticks);
    out.storeNullable("Item", ItemStack.CODEC, item);
}
```

`ItemContainers.loadAllItems` / `saveAllItems` move a list of stacks through those types.

#### Block, block entity and menu wrappers

Extend these instead of the raw Minecraft base classes:

- `CompatBlock` - Block, with split `useItemOn` / `useWithoutItem` and `affectNeighborsAfterRemoval` on older versions
- `CompatEntityBlock` - BaseEntityBlock, same hooks
- `CompatBlockEntity` - load/save through `ValueInput` / `ValueOutput`
- `CompatContainerBlockEntity` - the same, for container block entities
- `CompatMenu` - includes `addStandardInventorySlots(Inventory, x, y)` on every version

```java
public class MyBe extends CompatBlockEntity {
    public MyBe(BlockPos pos, BlockState state) {
        super(MyBlocks.MY_BE, pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput in) { /* ... */ }

    @Override
    protected void saveAdditional(ValueOutput out) { /* ... */ }
}
```

On 1.20.1, override `componentStorageKey()` (for example `"SimpleMachines"`) if the block entity stores implicit item components in an existing NBT compound. Leave it null if you do not need that. The block entity writes that compound only while a Compat block's drops run (`CompatBlockEntity.LOOT`), so `copy_nbt` gets it but the placed block keeps no second copy.

#### Players, interactions, chunk tickets

- `Players.overlay(player, message)` - action-bar / overlay text
- `Players.reach(player)` - block interaction range
- `Interactions.TRY_WITH_EMPTY_HAND` - from `useItemOn`, meaning "try the empty-hand hook next". On 1.21.1, `Interactions.item(result)` maps that to `ItemInteractionResult`.
- `Interactions.back(result)` - for `MachineBlock` subclasses. On 1.20.5 to 1.21.1, `MachineBlock.useItemOn` returns `ItemInteractionResult`, so a subclass that implements the hook in `InteractionResult` should `return Interactions.back(result)`. On 26.x and 1.20.1 the method already returns `InteractionResult`, and `back` is the identity.
- `ChunkTickets.add(level, pos, radius)` / `remove(...)` - loading and ticking tickets that are not written to the vanilla ticket file. These static methods share one type, `workshopcore:chunk_loader`. If two mods hold the same chunk and radius with them, one `remove` drops both. Prefer `ChunkTickets.create(id)` for an isolated type per owner:

```java
ChunkTickets.Owner tickets = ChunkTickets.create(Identifier.fromNamespaceAndPath("mymod", "chunk_loader"));
// 26.x only: register during loader init (Fabric Registry.register, or NeoForge RegisterEvent)
tickets.register((id, type) -> Registry.register(BuiltInRegistries.TICKET_TYPE, id, type));
tickets.add(level, pos, radius);
tickets.remove(level, pos, radius);
```

Workshop Core's init registers only its own shared type, `workshopcore:chunk_loader`. It never registers `create` owners, so on 26.x each owner registers its own type exactly once. Older versions do not need a registry call; `create` still returns an isolated type.

#### Item helpers

- `Comps.get/set/has/remove/getOrDefault(stack, type)` - item components. On 1.20.1 pass your existing compound key as well, e.g. `Comps.get(stack, "SimpleMachines", type)`, or set `storage("SimpleMachines")` when you build the type. The extra key is ignored on later versions.
- `Stacks.consume(stack, count, entity)`, `Stacks.hash(stack)`, `Stacks.limit(container, stack)`, `Stacks.OPTIONAL_CODEC`

#### GUI and vertices

- `Gui.blitSprite(graphics, sprite, x, y, w, h)` and the nine-argument form with texture size and UV. On 26.x the graphics type is `GuiGraphicsExtractor`; on older versions it is `GuiGraphics`.
- `Verts.add(consumer, x, y, z, argb, u, v, overlay, light, nx, ny, nz)`

#### RenderCompat

Package `com.workshopcraft.workshopcore.compat.client`.

- `cutoutBlocks()` / `translucentBlocks()` - block render types
- `light(level, pos)` - packed light
- `rotate(pose, quaternion)` - pose rotation

```java
RenderCompat.rotate(pose, rotation);
int light = RenderCompat.light(level, pos);
```

#### 1.20.1-only stand-ins

These exist so 1.20.1 code can keep the later component and network-codec names. On 1.21.1 and 26.x, use the vanilla packages instead (`net.minecraft.core.component`, `net.minecraft.network.codec`).

- `com.workshopcraft.workshopcore.compat.component.DataComponentType` (builder has `storage(key)` and `name(name)`)
- `com.workshopcraft.workshopcore.compat.component.DataComponentMap` / `DataComponents` (`BLOCK_STATE`, `DYE`)
- `com.workshopcraft.workshopcore.compat.item.BlockItemStateProperties`
- `com.workshopcraft.workshopcore.compat.codec.StreamCodec` / `ByteBufCodecs`

### Sky / backdrop renderer

Package `com.workshopcraft.workshopcore.backdrop`. Available on every target (1.20.1, 1.21.1, 26.1.2, 26.2, 26.3). See Version differences for renderer and packet notes.

A backdrop is a named, data-driven sky. When one is set on a level it replaces the vanilla sun, moon, stars and end sky, and vanilla clouds are hidden. Fog and weather stay vanilla. Clearing the backdrop (or falling back to vanilla) shows clouds again. If nothing is set, the vanilla sky is left alone.

When `Backdrops.set` or `clear` changes the sky, the client runs a transition of N ticks (the assignment itself is applied immediately on the server). Login, datapack reload, dimension change, and level unload stay instant so a joining player or a recreated dimension does not play an entrance fade.

If one side has a warp layer, the default `auto` mode morphs between a stationary starfield and warp:

- Stationary to warp: existing stars start moving away from the warp vanishing point, accelerate, and elongate into streaks, while the destination warp field fades in over the same duration.
- Warp to stationary (or vanilla): new streaks stop spawning. Streaks already in flight decelerate, shorten, and fade out. Destination stars fade in and settle to a static field.

Other changes use a short crossfade (outgoing layers fade out, incoming layers fade in). A set that arrives while a transition is still playing starts a new transition from the current visual (in-flight streaks and moving stars are kept) rather than snapping. Pass `0` ticks for the 0.3.0 instant behaviour.

#### Data files

`data/<namespace>/workshopcore/backdrops/<name>.json`. The id is `<namespace>:<name>`.

```json
{
  "transition": { "duration_ticks": 60, "mode": "auto" },
  "layers": [
    { "type": "color", "color": "#000010" },
    { "type": "gradient", "top": "#000010", "horizon": "#1a0033", "bottom": "#000000" },
    { "type": "stars", "count": 2000, "brightness": 1.0, "seed": 1, "rotate_with_time": true, "drift": 0.4 },
    { "type": "warp", "count": 80, "speed": 1.0, "length": 8.0, "color": "#a0c8ff", "direction": { "yaw": 0, "pitch": 0 } },
    { "type": "body", "texture": "mymod:textures/environment/planet.png", "size": 24, "azimuth": 210, "altitude": 18, "spin": 0.05 }
  ]
}
```

This example is documentation only. Workshop Core does not ship backdrop data.

Layer types:

- `color` (alias `sky_color`): solid sky disc. `color` is `#RRGGBB` or `#AARRGGBB`.
- `gradient`: vertical wash. `top`, optional `horizon`, `bottom`.
- `stars`: static starfield. `count`, `brightness`, optional `color`, `seed`. Optional `rotate_with_time` follows the day cycle. Optional `drift` is extra rotation in degrees per second.
- `warp`: streaks that all lie on rays from one fixed vanishing point in `direction` (default toward -Z: yaw 0 pitch 0). They travel from that point toward the viewer and grow longer and brighter as they pass, like a starfield jump. `count`, `speed`, `length`, optional `color`. Optional `spread` is the cone half-angle in degrees around that direction (default 25). Optional `direction` is `{ "yaw", "pitch" }` in degrees.
- `body`: a textured disc. `texture` is an assets path. `size` is apparent diameter in degrees. `azimuth` and `altitude` are degrees (azimuth 0 is -Z, altitude 90 is zenith). Optional `spin` is revolutions per second. Optional `orbit_speed` (degrees per second) and `orbit_axis` (`{ "yaw", "pitch" }`, default straight up).

Optional top-level `transition`:

- `duration_ticks` (default 60, clamped to 0..1200) is used when `Backdrops.set(level, id)` or the set command has no explicit tick count. The incoming backdrop's value is used for a set; `clear` uses the outgoing backdrop's value, or 60 if there is none. `0` is instant.
- `mode` is `auto` (default), `crossfade`, or `warp`. `auto` uses the star/warp morph when a warp layer is involved, and a crossfade otherwise. `crossfade` always blends. `warp` forces the morph when stars or warp are present.

Layers draw in list order, back to front. Textures come from resource packs.

Defaults: `data/<namespace>/workshopcore/backdrop_defaults.json`

```json
{
  "dimensions": {
    "minecraft:the_end": "mymod:end_dark"
  },
  "dimension_types": {
    "simplemachines:portal_void": "simplemachines:void_sky"
  }
}
```

A dimension id wins over a dimension type. Definitions use the highest-priority pack for each id. Default files from every pack are merged in pack order, later packs winning on the same key. On first load of a level, if nothing is saved, the default is applied and saved. After that the saved value wins, including after `/reload` and a server restart. `Backdrops.clear` (and the clear command) saves an explicit vanilla state, so a default is not reapplied until the save is gone. If a saved id is missing after a reload, the sky is vanilla until a valid id is set; the saved id is kept.

A backdrop will not show in a dimension whose type has `skybox: none`, because vanilla never runs the sky pass there.

#### API and command

```java
Backdrops.set(level, Identifier.parse("homebound:warp"));
Backdrops.set(level, Identifier.parse("homebound:warp"), 80);
Backdrops.clear(level);
Backdrops.clear(level, 0);
Optional<Identifier> current = Backdrops.get(level);
boolean loaded = Backdrops.exists(Identifier.parse("homebound:warp"));

BackdropEvents.listen((level, oldId, newId) -> {
    // fired on set, clear, and first default apply (when the assignment changes, not when the client finishes the fade)
});
```

The 0.3.0 methods `set(level, id)` and `clear(level)` are unchanged in signature. They now pick a duration from the backdrop JSON as described above. `set(level, id, transitionTicks)` and `clear(level, transitionTicks)` override that duration; `0` is instant. `Backdrops.set` throws if the id is not loaded. Listeners still fire immediately when the saved assignment changes.

```
/workshopcore backdrop get
/workshopcore backdrop set <id> [ticks]
/workshopcore backdrop clear [ticks]
```

Permission 2, current level. Simple Void can wrap this as `/void backdrop` later.

The current id is stored per level with `SavedDataType` under `workshopcore:backdrop`. Backdrop JSON lives in server data packs, so the client is sent the validated definitions (not just ids) on login, on datapack reload, and when a player changes dimension. The current assignment is also sent on set, clear, login, reload, and dimension change. When a level unloads, clients drop the cached assignment for that dimension key so a later runtime dimension with the same key cannot keep a stale sky. Disconnect also clears the client cache.


### Hazards

Package `com.workshopcraft.workshopcore.hazard`. Available on every target, same as backdrops. See Version differences for haze hook notes.

These helpers are for area hazards such as Simple Void's no-air volumes. Damage types live in the consumer's datapack. Protective gear is data-driven. Haze is a per-player fog and screen tint.

#### Damage

Define a damage type at `data/<namespace>/damage_type/<name>.json` (vanilla format). Then:

```java
ResourceKey<DamageType> type = HazardDamage.key(Identifier.parse("simplevoid:no_air"));
DamageSource source = HazardDamage.source(level, type);
boolean applied = HazardDamage.hurt(entity, type, 2.0F);
```

`source` looks up the type in that level's registry and throws if it is missing. `hurt` applies that source on the server and returns whether damage was applied. It does nothing and returns false if the entity is not on a `ServerLevel`.

#### Protective gear

`data/<namespace>/workshopcore/hazard_protection/<name>.json`. Several files may cover the same hazard.

```json
{
  "hazard": "simplevoid:no_air",
  "items": ["minecraft:iron_helmet", "#minecraft:head_armor"],
  "slots": ["head", "chest", "legs", "feet", "mainhand", "offhand"],
  "wear": { "amount": 1, "interval_ticks": 20 }
}
```

`items` is a list of item ids or `#tags`. `slots` is one or more of `head`, `chest`, `legs`, `feet`, `mainhand`, `offhand`. `wear` is optional (defaults are amount 1 and 20 ticks).

Files are loaded on datapack reload. The player is protected against a hazard when every slot listed by any file for that hazard has an equipped item accepted by at least one of those files that lists that slot. Adding a file that lists a new slot tightens the requirement. Alternative items for the same slot can be listed together, split across files, or expressed as a tag. A hazard with no loaded files is not protected by gear.

```java
boolean safe = HazardProtection.isProtected(player, Identifier.parse("simplevoid:no_air"));
boolean stillSafe = HazardProtection.tick(player, Identifier.parse("simplevoid:no_air"));
```

`isProtected` only inspects equipment and changes nothing, including in creative or spectator. `tick` is meant to be called once per server tick while the player is exposed. It returns `false` when the player is unprotected. Creative and spectator players skip wear and return `true`. Wear uses one server-side counter per player and hazard. The interval is the minimum `interval_ticks` among files for that hazard. When the interval elapses, each protected slot is damaged by the maximum `amount` among files that both list that slot and accept the equipped item. Items take damage and break the vanilla way. Counters reset when the player is unprotected, logs out, or datapacks reload.

#### Haze

```java
Haze.set(player, 0xFF336699, 0.65F, 40);
Haze.clear(player, 20);
```

`set` stores a per-player colour (`ARGB` int), density (`0..1`, clamped), and fade length in ticks, then syncs that state to that player only. Density `0` is the same as `clear`. `clear` drops the server state and fades the client out over the given ticks. The current state is resent with a 0-tick fade on respawn and dimension change, and is dropped on logout. The client interpolates from the current visual to the new target (including mid-fade changes), then tints the fog colour, tightens fog distance with density, and draws a light full-screen tint. Fog is applied on both loaders on every target. 26.x Fabric mixins `FogRenderer.setupFog`; 1.21.1 and 1.20.1 Fabric mixin `FogRenderer.setupFog` for distance and `setupColor` for colour (so later `levelFogColor` picks up the haze). NeoForge and Forge hook `ViewportEvent` for fog planes and colour.

```
/workshopcore haze set <color> <density> [ticks]
/workshopcore haze clear [ticks]
```

Permission 2. `color` is `#RRGGBB` or `#AARRGGBB` (the `#` and a `0x` prefix are optional). `density` is `0..1`. `ticks` defaults to 20 and is clamped to 0..1200.

Test helpers, also permission 2, used by the sky test pack:

```
/workshopcore hazard protected <hazard>
/workshopcore hazard tick <hazard>
/workshopcore hazard hurt <hazard> [amount]
```

`protected` reports whether the calling player is protected and does not apply wear. `tick` runs one `HazardProtection.tick` and reports helmet wear. `hurt` calls `HazardDamage.hurt` with the hazard id as the damage type (amount defaults to 1).


### Screwdriver

Package `com.workshopcraft.workshopcore.screwdriver`. Available on every target, same as backdrops and hazards. See Version differences for alias and keep-tool notes.

Workshop Core registers one shared item, `workshopcore:screwdriver`. It stacks to 1 and has no durability. The recipe is an iron ingot over a stick. On 26.x the key is the string `#c:ingots/iron`; on 1.21.1 it is `{ "tag": "c:ingots/iron" }`; on 1.20.1 Fabric it is `{ "tag": "c:iron_ingots" }` and on 1.20.1 Forge `{ "tag": "forge:ingots/iron" }`. There is no Workshop Core creative tab; consumers should show the item in their own tabs, and `/give @s workshopcore:screwdriver` also works.

The hook checks the item tag `workshopcore:screwdrivers`, which contains `workshopcore:screwdriver`. The same item is also added to `c:tools/screwdriver`. Workshop Core registers the loader use-block event (Fabric `UseBlockCallback`, NeoForge `PlayerInteractEvent.RightClickBlock`) so sneak-use reaches the handlers.

```java
if (Screwdrivers.isScrewdriver(stack)) {
    // the held item is the shared screwdriver, an alias, or another item in the tag
}

public class MyBlock extends Block implements ScrewdriverTarget {
    @Override
    public ScrewdriverResult useScrewdriver(ScrewdriverContext ctx) {
        if (ctx.isClientSide()) return ScrewdriverResult.SUCCESS;
        // ctx.sneaking(), ctx.face(), ctx.location(), ctx.player(), ctx.held()
        ctx.click();
        ctx.ratchet();
        ctx.overlay(Component.literal("Toggled"));
        return ScrewdriverResult.SUCCESS;
    }
}

Screwdrivers.register(MyBlocks.CABLE, ctx -> { /* ... */ return ScrewdriverResult.SUCCESS; });
Screwdrivers.register(MyTags.PIPES, ctx -> { /* ... */ return ScrewdriverResult.PASS; });
Screwdrivers.register(state -> state.is(otherModBlock), ctx -> ScrewdriverResult.SUCCESS);
```

A block or its block entity can implement `ScrewdriverTarget`. For blocks the mod does not own, `Screwdrivers.register` takes a block, a block tag, or a `Predicate<BlockState>`. First registered match wins after the interface.

`ScrewdriverContext` holds the level, pos, state, player, held stack, hand, and hit (with `face()` and `location()`), plus `sneaking()` and `isClientSide()`. `click()`, `ratchet()`, and `overlay(Component)` only run on the server. Handlers must run on both sides and only change the world on the server. Return `SUCCESS` on the client too when the click would be handled, so the arm swings. `FAIL` means the click was handled but nothing changed. `PASS` lets the next handler or vanilla try.

Dispatch order:

1. The block implements `ScrewdriverTarget`.
2. The block entity implements `ScrewdriverTarget`.
3. The first matching `register` callback.
4. If the block is in `workshopcore:screwdriver_rotatable`, default rotation.
5. Otherwise `PASS`.

Default rotation is opt-in through the block tag `workshopcore:screwdriver_rotatable`. Workshop Core ships that tag empty. A use (not sneaking) applies `Rotation.CLOCKWISE_90`; sneak-use applies `COUNTERCLOCKWISE_90`, using `BlockState.rotate`, which covers `FACING`, `AXIS`, stairs and similar. If rotate returns the same state, the hook passes. Do not add blocks that already have their own screwdriver behaviour to this tag.

#### Keep-tool recipes

Type `workshopcore:crafting_shapeless_keep_tool`. A shapeless recipe plus a `keep` ingredient that is handed back instead of being used up. The kept item must also be listed in `ingredients`. On 26.x Fabric the serializer is opted into `RecipeSynchronization` client recipe sync. That Fabric API does not exist on 1.21.1 or 1.20.1; those versions sync the keep-tool serializer through the vanilla `fromNetwork` / `toNetwork` path once it is registered on both sides. On 26.x the ingredients can be strings (`"minecraft:book"`, `"#workshopcore:screwdrivers"`) and the result uses `id`. On 1.21.1 the same fields must be objects (`{ "item": "minecraft:book" }`, `{ "tag": "workshopcore:screwdrivers" }`) and the result still uses `id`. On 1.20.1 use the same object form, but the result uses `item` instead of `id` (Workshop Core rewrites its own screwdriver recipe when it builds that target).

```json
{
  "type": "workshopcore:crafting_shapeless_keep_tool",
  "category": "misc",
  "ingredients": [
    "minecraft:book",
    "#workshopcore:screwdrivers",
    "#c:ingots/copper"
  ],
  "keep": "#workshopcore:screwdrivers",
  "result": {
    "id": "simplebooks:guide"
  }
}
```

Consumers should use this type and delete their own keep-tool serializers.

#### Migrating an old screwdriver

The consumer that used to own the old item id calls `Screwdrivers.alias` during init, and must not register that item itself.

```java
Screwdrivers.alias(Identifier.fromNamespaceAndPath("simplemachines", "screwdriver"));
```

On NeoForge (and 1.21.1 NeoForge) this calls `addAlias` on the item registry. Lookups of the old name resolve to `workshopcore:screwdriver` when the old name is not registered, so items already in a world or a chest remap when the world loads. On Forge 1.20.1 there is no `addAlias`; `alias` records the old id and remaps it through `MissingMappingsEvent` when a world with the old item loads.

On Fabric there is no equivalent remap. `alias` registers a hidden item under the old id. It converts to `workshopcore:screwdriver` when it is in a player's inventory or used. Items sitting in a closed chest keep the old id until taken out. They still work in the hook and in keep-tool recipes if you also list the old id (optional) in `workshopcore:screwdrivers` and `c:tools/screwdriver`. On 26.x the hidden item also uses the shared name and model; on 1.21.1 and 1.20.1 those item properties are not available, so the alias keeps its own id until it converts.

Do not register the old item yourself. If it is already registered, Fabric `alias` logs a warning and does nothing; NeoForge `addAlias` only applies when the old name is absent.

Show `Screwdrivers.item()` in your creative tab, remove your old screwdriver recipe, and point any remaining tag checks at `Screwdrivers.SCREWDRIVERS` or `c:tools/screwdriver`.


### Connected textures

Package `com.workshopcraft.workshopcore.ctm` (client code in `ctm.client`). Client only: it changes block models, not blocks. Glass and other blocks can join up into one panel with a single frame around the outside and no lines between blocks.

Available on all ten targets. The resource file format and the Java API are the same everywhere; only the model hook differs (below).

#### Opting a block in

Add a client resource file at `assets/<ns>/workshopcore/connected_textures/<name>.json`, in your mod jar or a resource pack:

```json
{
  "blocks": ["simplemachines:frame_glass", "simplemachines:clear_glass"],
  "tiles": "simplemachines:block/ctm/frame_glass",
  "connect": "block",
  "hide_inner_faces": false,
  "match": ["simplemachines:block/frame_glass"]
}
```

- `blocks` - block ids (one string or a list). Unknown ids are skipped, so a file can name blocks from optional mods.
- `tiles` - a texture folder, which means `<folder>/0` to `<folder>/4`, or a list of exactly five texture ids in tile order. They must be under `textures/block/` so they end up in the block atlas.
- `connect` - when two blocks join. `"block"` (default) means the same block. `"state"` means the same block state. `"#ns:tag"` means any block in that block tag. Any other id must be a rule registered with `ConnectedTextures.registerRule`.
- `hide_inner_faces` - optional, default false. Drops a block's face when the block on that side connects. Vanilla glass, stained glass and other `HalfTransparentBlock`s already cull these faces. Turn this on for see-through blocks that do not, otherwise the inner faces show through.
- `match` - optional sprite ids. Only quads drawn with one of these sprites are retextured, so a framed block can keep its frame and connect only its glass. Without `match`, every axis-aligned face quad of the model is retextured.

Files are read again on every resource reload (F3+T or changing packs). A file that fails to parse is logged and skipped. If a tile is missing from the atlas, a warning is logged and the block draws its normal model.

A neighbour counts as joined only when its own face on that side is visible. If the block in front of it connects too, it does not join. This means an L-shaped wall keeps a border along the inside corner, and the edges of a cube keep their frame.

#### Tile format (for artists)

Five square tiles, all the same size (16x16 or larger), drawn like a full block face:

| Tile | File | What it shows | Used where |
|---|---|---|---|
| 0 | `0.png` | full border on all four sides | a block on its own, usually your normal texture |
| 1 | `1.png` | no border | the middle of a panel |
| 2 | `2.png` | border on top and bottom only | a horizontal run |
| 3 | `3.png` | border on left and right only | a vertical run |
| 4 | `4.png` | no edges, just the four corner pixels | inside corners where a diagonal neighbour is missing |

Each face is split into quarters. Each quarter takes the matching quarter of one tile, chosen from its two side neighbours and the diagonal between them. That gives all 47 border combinations from five tiles. Tiles are placed by block position on the face, like a vanilla full face with no rotation. Model UV rotation and `uvlock` are ignored for retextured quads, so keep the tiles symmetric or check them on each face. Animated tiles work if every tile has the same `.mcmeta`. The render layer comes from the original model, so glass that is cutout stays cutout.

You only have to draw tile 0. `scripts/ctm-tiles.py` (needs Python 3 and Pillow) builds the other four from it by removing the border:

```sh
python3 scripts/ctm-tiles.py glass.png src/main/resources/assets/<ns>/textures/block/ctm/glass 1
```

The last argument is the border width in pixels (default 1). The script also copies `glass.png.mcmeta` next to each tile if there is one. Touch up tile 1 by hand if the middle pattern repeats too often.

#### Java API

```java
// common init; safe on a dedicated server
ConnectedTextures.registerRule(Identifier.fromNamespaceAndPath("simplemachines", "same_frame"),
        (level, pos, self, otherPos, other, face) -> other.getBlock() instanceof FrameGlassBlock);
```

- `ConnectRule.connects(BlockGetter level, BlockPos pos, BlockState self, BlockPos otherPos, BlockState other, Direction face)` - true if `other` should join `self` on `face`. It is called from chunk meshing threads, so only read the level.
- `ConnectedTextures.registerRule(Identifier, ConnectRule)` - lets resource files name the rule in `connect`. Register before resources load (mod init).
- `ConnectedTextures.rule(Identifier)`, `ConnectedTextures.tag(TagKey<Block>)`, `ConnectedTextures.parse(String)` - look up the built-in rules: `ConnectedTextures.SAME_BLOCK` (`workshopcore:block`) and `ConnectedTextures.SAME_STATE` (`workshopcore:state`).

#### How it hooks the model pipeline

- NeoForge 26.x: `ModelEvent.ModifyBakingResult` wraps the block state models of listed blocks in a `DelegateBlockStateModel`. Its level-aware `collectParts` returns parts with retextured quads.
- NeoForge 1.21.1 and Forge 1.20.1: `ModelEvent.ModifyBakingResult` wraps the baked models in a `BakedModelWrapper`. `getModelData` works out the connections and `getQuads` reads them back from the `ModelData`.
- Fabric 26.x: a `ModelLoadingPlugin` wraps them after bake (`modifyBlockModelAfterBake`). The wrapper's renderer API `emitQuads` emits the retextured quads.
- Fabric 1.21.1 and 1.20.1: the same plugin uses `modifyModelAfterBake` and wraps the model in a `ForwardingBakedModel` whose `emitBlockQuads` emits the retextured quads, with the block's chunk render layer as the blend mode. It works with Indigo (Fabric API's default renderer). Other renderer API implementations such as Sodium should work but are untested.
- Only the world model changes. Item models and blocks held or dropped look normal.
- The wrapper uses the wrapped model's plain quads. If another mod also replaces the same block's model with custom renderer API geometry, whichever wrapper runs last wins.


### Machines (1.0)

Package `com.workshopcraft.workshopcore.machine`. Workshop Core 1.0 adopts Simple Machines' block and save layout natively: part-assembled chassis, machine blocks with tier and panel block states, power parts, shared parts behind feature requests and machine items that keep their parts. Internals live in `machine.internal` and are not API. 1.0 is a breaking release; code written for 0.8 machines must move to the builders below.

#### Feature requests

Core registers no shared item, recipe, loot entry or tab entry unless some mod asks for its feature. Features (`CoreFeatures`): `power_coupling_lv`, `power_coupling_mv`, `power_coupling_hv`, `gearbox`, `engine`, `machine_parts` (control board, the 31 panels and 31 worktops) and `sm_legacy_aliases` (maps `simplemachines:control_board`, `*_panels` and `*_worktop` to the Core ids; implies `machine_parts`), `milk` (the shared milk fluid), `dolly` (the shared dolly), `uranium` (ore, raw, ingot, nugget and storage blocks) and `salt` (`workshopcore:salt`).  On Fabric 1.21.1 and 1.20.1 the alias items get their models from a built-in resource pack (`workshopcore:sm_aliases`, always on), which Core adds only when it registers aliases. When that feature is on, Core also remaps those ids in a machine or chassis's saved part lists as they load, on every loader (so a 2.2 world on Fabric no longer keeps `simplemachines:oak_worktop` in the block data and drops the stand-in on disassembly). Pickup of items still uses the loader aliases. `PartAliases.register(oldId, newId)` from mod init adds further remaps for saved part lists; `PartAliases.resolve(id)` is the lookup. Core registers the `sm_legacy_aliases` table itself, so Simple Machines does not need to register those ids.

Declare them in metadata (preferred). Fabric, `fabric.mod.json`:

```json
"custom": { "workshopcore:features": ["gearbox", "machine_parts"] }
```

NeoForge and Forge, `mods.toml` / `neoforge.mods.toml`:

```toml
[modproperties.yourmod]
"workshopcore:features" = ["gearbox", "machine_parts"]
```

Or in code: `CoreFeatures.require(MOD_ID, CoreFeatures.GEARBOX, CoreFeatures.MACHINE_PARTS)` from the mod constructor on NeoForge and Forge, or from a `workshopcore` entrypoint (`CoreFeatures.Entrypoint#requestFeatures`) on Fabric. Requests freeze when Core registers its items; a later request logs an error and is ignored. `CoreFeatures.enabled(feature)`, `byId`, `all`, `requests`, `frozen`.

`milk` registers a shared milk fluid, exposed as `CoreFluids.milk()`. On NeoForge and Forge, Core calls `NeoForgeMod.enableMilkFluid()` / `ForgeMod.enableMilkFluid()` in its constructor (after reading every mod's metadata), and `CoreFluids.milk()` is the loader's `minecraft:milk`, so there is one milk in the game. On Fabric, Core registers a still fluid `workshopcore:milk` with no flowing fluid or block, and hooks the vanilla milk bucket to it (1000 mB). Declare `milk` in metadata on NeoForge and Forge: `enableMilkFluid()` has to run in Core's constructor, so a later `CoreFeatures.require` is too late. The bucket is always `minecraft:milk_bucket`. Bottles (250 mB) are used only if some item is in `#workshopcore:milk_bottles`; Core ships that tag empty, and `CoreFluids.milkBottle()` is the first item in it, or null. `CoreFluids.isMilk(fluid)`, `isMilkBottle(stack)` and `present()` are the checks. `MachineTank` filters accept this fluid like any other (`MachineTank.builder(8000).only(CoreFluids.milk())`).


`dolly` registers the shared dolly item `workshopcore:dolly` (stacks to 1, one item model, no slowness). Sneak-use an empty dolly on a block in `#workshopcore:dolly_carryable` to pick it up; use a loaded dolly to place the block. Core's own tag lists vanilla chests, trapped chests and ender chests. Other mods add their blocks to the tag (Simple Machines will tag its machines, Simple Barrels its barrels including the copper, iron and steel fluid barrels). Only tagged blocks can be carried. The dolly stores the full block state (including facing) and the unstripped block-entity data, so tank contents, upgrades and components survive; nothing in that path caps amount or strips fluid NBT. After a successful save it empties the block entity, then removes the block, so loot and `preRemoveSideEffects` cannot spill or duplicate the contents. Ender chests are carried with empty data (the inventory is per-player). A locked chest or a private Core machine is refused. A double chest is refused (a `DollyCarryable` hook may carry both halves). Two-block machines (a Core machine with height 2, or a block with `half`, such as More Foods' churn) are picked up whole from either half and placed only if both spaces are free. On place, facing follows the player; other saved properties (tier, panel, and so on) are kept; `sendBlockUpdated` runs after the data is loaded so the client syncs. Pickup respects adventure mode, spawn protection, `mayBuild` / `mayInteract`, and the loader's block-break event, so claim mods that cancel that event also refuse the dolly.

Register `DollyCarryable` with `Dollies.register(block|tag|predicate, handler)`, or implement it on the block, for awkward shapes or a custom empty/place path. Prefer `Dollies.register(Supplier<Block>, handler)` (or look the block up in the hook) so block references are resolved at pickup, not in a constructor. Hook lookup is most-specific wins: a `DollyCarryable` on the block itself beats every registered hook; an exact block registration beats a tag; a tag beats a predicate; a tie goes to the most recently registered hook. Unbreakable blocks (destroy speed below 0, such as bedrock) are refused even when tagged, unless the chosen hook returns true from `allowUnbreakable()` (default false). The default `empty()` also drains non-Container fluid storage the loader can see (NeoForge/Forge fluid capabilities and Fabric `FluidStorage`). The item tag `#workshopcore:dolly` contains `workshopcore:dolly`; use it to PASS a dolly click through your block (an empty barrel must not swallow the item) without depending on Core's item class. `Dollies.isDolly(stack)` is the same check. A loaded dolly shows the carried block's name in the tooltip, and renders that block's state scaled on the dolly in hand, in the hotbar and when dropped (on 1.20.1 a simple loaded-model variant is used instead of a special renderer).


Removal is silent: Core sets the blocks to air with `UPDATE_SKIP_BLOCK_ENTITY_SIDEEFFECTS` (and `removeBlockEntity` first on 1.21.1 and 1.20.1), so `ConduitBlockEntity.preRemoveSideEffects` does not run and filter items are not popped or duplicated. Extra structure is expressed on the hook:

- `companions(level, pos, state)` returns extra world positions moved with the base (a turbine base plus up to five blades, both halves of a door, hatch or shutter, a cryopod and its bed). Core stores each as a relative offset in `CarriedBlock.parts()`, rotates those offsets and their facing with the base when it is placed, and places them only if every space is free.

```java
Dollies.register(TURBINE, new DollyCarryable() {
    @Override public BlockPos basePos(Level level, BlockPos pos, BlockState state) {
        return turbineBase(level, pos); // from a blade, walk down to the base
    }
    @Override public List<BlockPos> companions(Level level, BlockPos pos, BlockState state) {
        return turbineBlades(level, basePos(level, pos, state)); // 1 to 5 above the base
    }
});
```

- `discard(level, pos, state)` returns positions that are permission-checked, emptied and removed, but not stored or re-placed (quarry frames and the drill head). Rebuild them in `afterPlace`.

```java
@Override public List<BlockPos> discard(Level level, BlockPos pos, BlockState state) {
    return quarryFramesAndHead(level, pos);
}
```

- `beforePickup(level, pos, state, player)` runs after permission checks and before capture. Return false to veto, or tidy up and return true (close an active portal gate). Keep `canCarry` free of world changes.

```java
@Override public boolean beforePickup(Level level, BlockPos pos, BlockState state, Player player) {
    if (isPortalActive(level, pos)) closePortal(level, pos);
    return true; // or false to refuse while the gate is open
}
```

- `afterPlace(level, pos, state, player, carried)` runs after a successful place, default or custom, so you can reconnect conduits, re-plan a quarry, or refresh a turbine.

```java
@Override public void afterPlace(Level level, BlockPos pos, BlockState state, Player player, CarriedBlock carried) {
    reconnectConduits(level, pos);
    planQuarry(level, pos);
}
```


Old `simplebarrels:dolly` items remap to `workshopcore:dolly`. On NeoForge this is a registry `addAlias`, so `/give simplebarrels:dolly` and items already in a world resolve to `workshopcore:dolly` when the old id is not registered. Fabric registers a hidden alias item under the old id (skipped if Simple Barrels still registers it). On Forge 1.20.1, Core calls `ForgeRegistry.addAlias` during the item `RegisterEvent` (lowest priority, while the registry is unlocked) and binds the existing `workshopcore:dolly` holder under the old id so `/give` works, and still remaps missing ids in existing worlds and inventories through `MissingMappingsEvent`. It does not register an item in Simple Barrels' namespace. On 1.21.1 and 26.x, a loaded dolly's `simplebarrels:carried_block` component (`{block, data}`) is migrated to `workshopcore:carried_block` (`{block, state, data}`). On 1.20.1, the item NBT key `CarriedBlock` (`{Block, Data}`) is read and rewritten in Core's form (`{block, state, data}`).

The recipe is shaped `I  / IS / III` (`I` is `#c:ingots/iron`, or `minecraft:iron_ingot` on 1.20.1; `S` is a stick), gated on the `dolly` feature. The recipe unlocks when the player has an item in `#workshopcore:dolly_carryable` (item tag). Core lists the vanilla chest items there; add your carryable items to the same item tag if you want the recipe to unlock from them.

For Simple Barrels 3.0 to drop its own dolly: request the `dolly` feature in metadata, and do not register `simplebarrels:dolly`, `simplebarrels:carried_block`, the old recipe or its advancement. Tag every barrel in `#workshopcore:dolly_carryable` (block tag), including the fluid barrels (`copper_fluid_barrel` 16000 mB, `iron_fluid_barrel` 64000 mB, `steel_fluid_barrel` 256000 mB, 26.1 only). Add the barrel items to the `#workshopcore:dolly_carryable` item tag. In `BarrelBlock` (and `FluidBarrelBlock`) PASS when the held item is in `#workshopcore:dolly`, or sneak pickup never reaches the dolly and an empty barrel will swallow it. If the default empty-before-remove is not enough for a fluid barrel, register a `DollyCarryable` that clears the tank after capture. Leave the barrel block-entity format alone; Core copies it through and reloads it. Do not keep a second dolly recipe.


`uranium` registers `workshopcore:uranium_ore`, `deepslate_uranium_ore`, `raw_uranium`, `uranium_ingot`, `uranium_nugget`, `raw_uranium_block` and `uranium_block`. Ores drop raw uranium (silk touch keeps the ore) and need a stone pickaxe. Core does not add worldgen; consumers own oregen and loot. Recipes: smelt or blast ores and raw uranium to an ingot (0.7 XP), 9 nuggets to an ingot and back, 9 ingots to a block and back, 9 raw to a raw block and back. Tags on 26.x and 1.21.1 are `#c:ores/uranium`, `#c:raw_materials/uranium`, `#c:ingots/uranium`, `#c:nuggets/uranium`, `#c:storage_blocks/uranium` and `#c:storage_blocks/raw_uranium`. On 1.20.1 Forge those become `#forge:...`; on 1.20.1 Fabric Core also emits the older `#c:uranium_ores`, `#c:uranium_ingots`, `#c:uranium_nuggets`, `#c:raw_uranium` and `#c:uranium_blocks` names.

`salt` registers `workshopcore:salt`, tagged as `#c:dusts/salt` and `#c:salt` (on 1.20.1 Forge, `#forge:dusts/salt`). `morefood:item_salt` aliases to `workshopcore:salt` the same way as `simplebarrels:dolly` (Fabric alias item if the old id is free, NeoForge `addAlias`, and on Forge 1.20.1 `addAlias` plus the holder bind so `/give` works, plus `MissingMappingsEvent`). A water bucket in a furnace (not a blast furnace or smoker) smelts to salt. Vanilla furnaces do not return a crafting remainder on the input, so Core places the empty bucket in the fuel slot when that slot can hold it (a hopper below already pulls empty buckets from fuel, the same as a lava bucket). If the fuel slot is occupied, the empty bucket sits in a hidden remainder that a hopper below also pulls, is given to the player when they take the salt from the result, and is dropped if the furnace is broken. Leaving the empty bucket in the input would stall a hopper-fed furnace, and a "salt bucket" item would be a worse leftover, so those were not used.

Radiation is always on (not a feature key). `Radiation.apply(entity, ticks, amplifier)` or `Radiation.apply(entity, ticks, amplifier, profileId)` gives the entity the `workshopcore:radiation` effect and stores a `RadiationProfile` on the entity (it survives save and load). If no profile is given, `workshopcore:default` is used. If several sources apply, the last profile wins, and amplifier and duration keep the higher or longer value the vanilla way. `Radiation.profile(entity)` returns the stored profile. Register more profiles with `RadiationProfiles.register(id, profile)` and an immutable `RadiationProfile.builder()`. Core also ships `workshopcore:none`, which applies the effect with no Core symptoms so a consumer can do its own.

The default profile (all values scale with effect level unless noted) is: `-2` max health per level as an attribute modifier while the effect is active (removed when it ends, and never reduces max health below 1 heart), natural food regen multiplied by `0.5` at level I (`pow(0.5, level)` at higher levels), a 15% chance every 10 seconds of nausea lasting 8 seconds at level I, and `0.5` radiation damage every 30 seconds per level that will not drop health below half a heart. Damage uses the datapack type `workshopcore:radiation` (death message "succumbed to radiation"). Milk does not clear the effect: Core restores it after `removeAllEffects`, and on Forge 1.20.1 the effect has no curative items, so milk's `curePotionEffects` path leaves it alone. Behaviour is server-side only. `config/workshopcore-server.properties` has `radiationMultiplier` (default `1.0`, range 0 to 10) which scales all four Core symptoms (max-health loss, regen reduction, nausea chance and duration, and damage).

`CoreParts.GEARBOX.get()` (and the other `CoreParts` holders) throws an error naming the feature when it is not enabled. Gated recipes carry a `workshopcore:feature` condition (`neoforge:conditions` / Forge `conditions`, and a Fabric resource condition), with optional `item` (only if that item exists) and `unless_mod` fields. Mods can use the same condition in their own data.

#### Power parts

Every machine needs a power part. `PowerPart.builder(id).drive(Drive).voltage(Voltage.LV|MV|HV|NONE).intake(fePerTick).capacityFloor(fe).build()` (NONE only for a part that carries no energy), registered with `PowerParts.register(part)` and tagged `#workshopcore:power_parts`. Core's parts (`PowerParts`): `COUPLING_LV/MV/HV` (energy, intake 1000/8000/64000 FE), `GEARBOX` (crank, LV) and `ENGINE`, the Stirling Engine (furnace fuel, LV). Item ids `workshopcore:power_coupling_lv`, `_mv`, `_hv`, `workshopcore:gearbox`, `workshopcore:engine` are permanent.

Tags: `#workshopcore:power_parts` (every power part) and `#workshopcore:drives/fuel` (`PowerParts.FUEL_DRIVES`, fuel-burning power parts). Core puts its Stirling Engine in `drives/fuel` (present only when the `engine` feature is on); Simple Machines adds its furnace assembly and More Foods its firebox. Any item in `drives/fuel` fits at the power stage as an LV `Drives.FUEL` part, with no `PowerParts.register` needed; a registered part wins over the tag. There are no crank or energy drive tags; use `#workshopcore:power_parts` and the part's `drive()`.

#### Assembly

`ChassisBlock.STEP` follows `ChassisStage`: 0 frame, 1 core fitted, 2 core screwed, 3 board fitted, 4 board screwed, 5 power fitted, 6 power screwed (upgrades go in here, one loose at a time), 7 panels fitted, 8 panels screwed, 9 worktop fitted. Screwing the worktop swaps the chassis for the core's machine. With `allowNoPanel`, a worktop may go on at step 6. A chassis built with `cores(...)` takes only the listed cores. Without it, a core fits only if its machine block comes from the same mod as the chassis and, when the machine lists tiers, one of them is the chassis tier (so a Simple Machines core is refused on a More Foods chassis). Panels must be a finish listed by both the chassis and the machine, or the part is refused and stays in hand. The chassis and machine remember the exact core, board, power, upgrade, panels and worktop items fitted (saved keys add `panels`), and unscrewing or disassembly gives back those items. Sneaking with a screwdriver removes the outermost part; on a finished machine it goes back to step 8 (or 6 with no panels).

- `ChassisBlock.builder(ChassisTier, Supplier<BlockEntityType<? extends ChassisBlockEntity>>).cores(names...).finishes(names...).build(props)`, or `.build(factory, props)` for subclasses. States: `step`, `facing`, optional `core` and `panel`.
- `ChassisTier(String name, double speed, double storage)`, `ChassisTier.BASIC`.
- `MachineCore.builder(id, Supplier<Block> machine)`: `.upgradeSlots(n)`, `.defaultDrive(Drive)`, `.accepts(Predicate<MachineUpgrade>)`, `.acceptsPower(Predicate<PowerPart>)`, `.upgradeRule(UpgradeRule)`, `.voltage(Voltage)` (the highest level the core supports: LV by default, MV or HV; NONE throws), `.overvoltage(Overvoltage)` (BLOW or REFUSE; if omitted, the machine follows `CoreConfig.overvoltage()`), `.extras(MachineExtras)`. A power part fits only if its voltage is at or below the core's ("That power part is above this machine's voltage rating"); `acceptsPower(part)` checks both that and the predicate.
- `MachineUpgrade.builder(id)`: `.extraHalfSteps(n)`, `.storageAdd(x)`, `.intakeAdd(x)`, `.capacityFloor(fe)`, `.drive(Drive)`, `.unique()`. Duplicates are allowed unless `unique()`; drive upgrades are always unique.
- `ChassisBlock`: `coreProperty()` and `panelProperty()` return `Property<String>` (or null), `coreValues()`, `panelValues()`, `acceptsCore(MachineCore)`, `forMachine(block, tier)`.
- `ChassisBlockEntity.extraData()`: a free compound saved as `extra`, for `MachineExtras`.
- `Assembly.registerCore(Identifier item, MachineCore)`, `registerUpgrade(Identifier item, MachineUpgrade)`, `core`, `coreFor(Block)`, `coreItem`, `upgrade`, `isPart`, `fit`, `tryFit`, `screw`, `unscrew`, `disassemble`, `parts(state, be)`, `ratchet`. Tags `CONTROL_BOARDS`, `#workshopcore:machine_panels`, `WORKTOPS` (`#c:worktops`).
- `fit` returns true when the click was used, which includes a refusal or a "wrong stage" hint, so true does not mean the part went on. `tryFit` returns `Fit.FITTED`, `REFUSED` or `PASS` (not a chassis).
- `Finishes`: `WOODS`, `COLOURS`, `METALS`, `STANDARD` (31, Simple Machines order), `register(finish, panelsItem)`, `of(stack)`, `panels(finish)`, `standardWithNone()`.

#### Machine blocks

`MachineBlock.builder(beType).tiers(ChassisTier...).finishes(...).allowNoPanel().defaultWorktop(id).light(n).extraProperties(...).height(2).owned().menuFirst().particles().interaction(MachineInteraction).build(props)` gives `FACING` and `LIT`, plus `tier` (two or more tiers), `panel` (two or more panel values) and `half` (height 2) states, the ticker, comparator output, rotate and mirror. Getters: `tierProperty()`/`panelProperty()` (`Property<String>` or null), `tiers()`, `hasTier`, `tier(state)`, `panel(state)`, `height()`, `owned()`, `interactions()`, `lootProperties()`, `base(state, pos)`. `particles()` adds furnace flame, smoke and crackle while lit (off by default, as on Simple Machines' chassis machines). `MachineBlock.lootTool(state)` gives the loot tool vanilla would require: none unless the block requires the correct tool, else the tool of its mineable tag.

Clicks, server side, in order:
- Item in hand: each `MachineInteraction.useItem`, then the empty-hand path.
- Empty hand: a drive with `handlesEmptyHand()` (the crank) cranks; a fully wound crank shows "Fully wound" (sneak to open the menu). Any other drive opens the menu. A private machine refuses a stranger's crank.
- Sneak, empty hand: each `sneakEmptyHand`, then the menu. `menuFirst()` opens the menu first.
- Screwdriver: a private machine refuses anyone but its owner ("This machine is private"), so strangers can neither disassemble it nor toggle its outputs; sneak disassembles; then each `MachineInteraction.screwdriver`; then, on an `owned()` machine, the owner toggles private; then, if the machine has output slots, the clicked side's auto-output.

`height(2)` adds a dummy upper half. Placing or finishing needs the space above, otherwise the chassis says "needs the space above it". The upper half must fit below the build limit and in replaceable space, or placement is refused. Breaking either half removes both; breaking the upper half breaks the lower one with the player's tool, so the lower half drops per its loot table (condition `half=lower`) and nothing drops in creative. Only the lower half has the block entity. Two-high machines cannot be pushed by pistons. Clicks, the screwdriver and the comparator on the upper half go to the lower one.

#### Machine block entities

`MachineBlockEntity(type, pos, state, slots, energyCapacity, maxEnergyIn[, maxEnergyOut])` is the machine base (`WorkBlockEntity` was removed in alpha.3). Implement `work(ServerLevel)`: one step, returning true if the machine worked (it sets `LIT`). Each tick runs `1 + (boost += extraHalfSteps) / 2` steps (boost keeps the remainder), stopping at the first false. Pay for a step with `tryStep(cost)`, which asks the drive. Hooks: `isInput`, `isOutput`, `accepts`, `onInputChanged`, `fuelSlot`, `energyPerStep` (default 10), `fallbackDrive`, `machineComponents`, `defaultOutputs(state)`, `exposed()`, `energyIn(side)`, `energyOut(side)`, `actorAllowed(player)`, `privateToggleOnScrewdriver()`, `redstoneControl()`, `menuMode()`, `menuInfo()`, `menuUpgrades()`.

Redstone (Simple Machines' auto crafter): return true from `redstoneControl()` and the machine saves `redstone` (0 always runs, 1 with a signal, 2 without) and skips its work steps while the mode says no. `redstoneMode()`, `setRedstoneMode`, `cycleRedstone()` (call it from your menu button), `redstoneAllows(level)`.

Parts and state: `core()`, `tier()`, `panel()`, `worktop()`, `panels()`, `board()`, `driveId()`, `powerPart()`, `upgrades()`, `upgradeList()`, `drive()`, `extraHalfSteps()`, `energy()`, `menuData()`, `ownership()`, `outputs()`, `setOutputs`, `toggleOutput`, `hasOutputs()`, `fits`, `store`, `insertOutput(stack[, slot], simulate)`, `outputsFit(stacks[, slotFor])`, `invalidateCapabilities()`. Public fields `progress`, `total`, `driveTicks`, `driveTotal`.

Sizes are worked out when parts change, not every tick:
- capacity = max(floor, base capacity x tier storage x (1 + sum of `storageAdd`)), where floor is the largest `capacityFloor` of the power part and upgrades.
- maxIn = base intake x tier storage x (1 + sum of `intakeAdd`), capped by the power part's `intake` when it has one. A machine with base intake 0 takes the part's intake, or the LV rate for an energy drive.
- maxOut = base out x tier storage.
- `ProcessMachine` job time = round(base time / tier speed); the cost per step stays the same.

Saved keys (Simple Machines' layout): `wc_layout` (1), `Items`, `energy`, `progress`, `total`, `worktop`, `panels`, `upgrades`, `drive`, `board`, `drive_ticks`, `drive_total`, `outputs`, `redstone`, `owner`, `private` (the last three only when set), and for tanks `fluid` and `fluid_amount` (tank 0), `fluid_1` and `fluid_1_amount` and so on, and `fluid_sides` (only when not the default). Auto-output runs every 8 ticks, staggered by position, only while some side is on.

`ProcessMachine<R>` is the recipe helper. R is whatever the mod matches with (a `RecipeHolder` of its own `RecipeType`, a record). Implement `findRecipe(level)`, `recipeTime(r)`, `outputs(r)` (stacks that must fit) and `consume(r)`. Optional: `results(r, level)` for random byproducts (what does not fit drops), `resultSlot(r, index)` to send result i to one output slot (default -1, the first slot that fits; More Foods uses `i == 0 ? 3 : 4` so a byproduct never lands in the main slot), `matches(r, level)` for a cheap recheck, `stepCost(r)`. The recipe is cached until an input slot's item or count changes (a stack grown in place by a menu, hopper or pipe counts too), so recipes that need a count are found as soon as the stack is big enough. Progress resets only when the recipe changes.

On 26.x an empty ingredient in a recipe JSON (such as `[]`) makes the server refuse to load, rather than skipping that recipe. Give every ingredient at least one item or a tag.

Menus: `MachineMenuData` (`menuData()`) has 9 slots: `PROGRESS`, `TOTAL`, `ENERGY_LO`/`HI`, `CAPACITY_LO`/`HI`, `GAUGE` (0..1000), `MODE` (`menuMode()`, the redstone mode by default) and `INFO` (`menuInfo()`, Simple Machines' layout: upgrade counts in bits 0 to 7 from `menuUpgrades()`, voltage tier + 1 in bits 8 and 9, bit 10 when the machine only sends, what the fuel slot takes in bits 11 and 12 from `Drive.menuFuel`: `FUEL_NONE`, `FUEL_ANY` or `FUEL_SOLID`, and bit 13 while a `REFUSE` machine is overvolted). Read them with `MachineMenuData.energy(data)`, `capacity(data)`, `progress(data)`, `gauge(data)`, `upgrades(data)`, `voltage(data)`, `sendsOnly(data)`, `fuel(data)` and `overvoltage(data)`. Tanks sync separately through `TankMenuData` (see Fluid tanks). Use a `SimpleContainerData(MachineMenuData.COUNT)` on the client.

Fuel slots in menus: return `MachineMenuData.acceptsFuel(data, player.level(), stack)` from the slot's `mayPlace`. It is safe on the client and matches the drive: nothing on a crank or energy machine, solid fuel for a `solidOnly()` FuelDrive, any furnace fuel otherwise. Without it the client slot takes coal on a crank machine and the server sends it back, so it flickers. A FuelDrive with a custom `accepts` filter shows as any fuel on the client; the server still filters with `Drive.acceptsFuel`. Custom drives that burn fuel should override `menuFuel`.

#### Drives

`Drive`: `tryStep(machine, cost)`, `gauge(machine)`, `usesEnergy()`, `acceptsFuel(machine, stack)`, `handlesEmptyHand()`, `crank(machine, player)`, `tick(machine, worked)`, `lit(machine)`. The fuel slot takes only what the drive's `acceptsFuel` allows, so a gearbox or coupling machine's fuel slot stays shut.

Fuel drives: `FuelDrive.builder().burn(Burn.VANILLA | WHILE_WORKING | UNTIL_FULL).burnPercent(n).accepts((machine, stack) -> ...).solidOnly().register(id)`. `VANILLA` lights when there is work and burns every tick until spent, and keeps the machine lit (Simple Machines' alloy furnace, with `burnPercent(66)`). `WHILE_WORKING` burns one tick per work step (Core's default). `UNTIL_FULL` also refuses to step while the energy buffer is full (Simple Machines' generator, with `solidOnly()`). An Overclocker's extra steps burn faster in every mode. `Drives.FUEL` is `FuelDrive.builder().register(workshopcore:fuel)`: while working, full burn time, any furnace fuel. `Drives.CRANK`, `FUEL` and `ENERGY` are registered as `workshopcore:crank`, `fuel` and `energy`. Use `Drives.register(id, drive)`, `get(id)` and `id(drive)`. Energy is exposed to cables only when the drive `usesEnergy()` or the machine produces (maxOut above 0), so a crank or firebox machine shows no cable connection. Capabilities are invalidated when the drive changes, when `exposed()` or the energy state flips, and when you call `invalidateCapabilities()` after changing an energy side.

#### Voltage

`Voltage.NONE/LV/MV/HV` (tiers -1..2, rates 0/1000/8000/64000 FE/t). Every core is rated (`MachineCore.builder(...).voltage(...)`, default LV); NONE is only for parts that carry no energy. A power part above the core's rating is refused at the power stage. The machine's working voltage (`voltage()`) is the fitted energy part's level, else the core's rating; a machine without energy (gearbox, engine) reports NONE and exposes no energy input at all, so no cable connects and it cannot be overvolted. `voltageRating(side)` and `voltageSent(side)` give the tier, or -1.

Cables call `receiveAtVoltage(side, sentTier, amount, simulate)`. Above the working voltage the core's `Overvoltage` applies: `BLOW` calls `blow(level)`, which clears the contents and calls `Voltage.blow(level, pos)` (removes the block and explodes with power 2; terrain breaks only if `Voltage.breaksTerrain` says so, default no). `REFUSE` takes nothing, skips its work steps and shows `overvolted()` (and `MachineMenuData.overvoltage(data)`) until the supply drops. `overvolts(side, tier)` is the check on its own; `overvoltageHit()` applies the rule once. A core that called `.overvoltage(BLOW)` or `.overvoltage(REFUSE)` keeps that choice. A core that left it unset, or a machine with no core, follows `CoreConfig.overvoltage()`.

Core producers push at their own level: `pushEnergy` (each tick, to `energyOut` sides) goes through `receiveAtVoltage` for a Core machine next door, at its declared tier with no averaging.

Energy from other mods' cables carries no level. Loaders pass it to `receiveForeign(side, amount, simulate)`, which judges it per side so that a spike does not take out a factory:

- Each side keeps the FE offered in each of the last `foreignWindowSeconds` (default 4 s, 80 ticks). The tier comes from `Voltage.foreignTier` given the average FE/t over that window, counting the offer being made.
- The default, `Voltage.FOREIGN_BY_RATE` (`Voltage.ofAverage`), adds `foreignHeadroomPercent` (default 25%) to the LV and MV limits: an average up to 1250 is LV, up to 10000 MV, anything above is HV. So a 1250 average is fine on an LV machine and 1251 is over; above 10000 is over on an MV machine.
- A side is not judged until its window has filled: nothing blows in the first 4 s after the machine is placed or loaded, or after a cable connects. A side with no offers for a whole window starts again, as a new connection. The windows are not saved.
- Within a tick the machine still takes no more than its intake (`EnergyBuffer.maxIn`). The window counts what was offered, not what went in.
- `Voltage.FOREIGN_LV` counts all foreign energy as LV (it never overvolts); set `Voltage.foreignTier = Voltage.FOREIGN_LV;` to use it. `Voltage.ofRate(fePerTick)` is the plain 1000/8000 rule with no headroom.
- `foreignTier(side, amount)` is the check on its own (-1 while the window fills); `countForeign(side, amount)` adds a final offer.
- On Fabric and NeoForge 26.x, where inserts are transactional, the offer is counted and the overvoltage rule runs only when the transaction commits, so a simulated or aborted insert neither counts nor blows a machine. On NeoForge 1.21.1 and Forge 1.20.1 only non-simulated offers count.

#### Core config

Core reads `config/workshopcore-server.properties` when it loads, on every loader, and writes it back with defaults for any missing key. Only the server uses it; nothing is synced to clients. Values outside their range are clamped.

| Key | Default | Range | Meaning |
| --- | --- | --- | --- |
| `foreignWindowSeconds` | 4 | 1-20 | Seconds of foreign energy averaged per side, and how long a new side goes unjudged |
| `foreignHeadroomPercent` | 25 | 0-100 | Headroom on the 1000 (LV) and 8000 (MV) limits for that average |
| `overvoltage` | BLOW | BLOW or REFUSE | Fallback for cores that have not set their own overvoltage rule. An invalid value is clamped to BLOW, with a log warning |

From code: `CoreConfig.foreignWindowSeconds`, `CoreConfig.foreignHeadroomPercent`, `CoreConfig.overvoltage()`, `CoreConfig.load(dir)`.


#### Fluid tanks

`MachineTank` is one tank in mB. `MachineTank.builder(capacityMb).only(Fluids.WATER)` (or `.filter(Predicate<Fluid>)`) `.io(Io.INPUT | OUTPUT | BOTH).build()` makes a normal tank; `MachineTank.infinite(Fluids.WATER).reported(1000).build()` makes an infinite one: a constant amount, drains never reduce it, fills are refused, and pipes and gauges see `reported` mB of `reported` (1000 by default; output only unless `.io` says otherwise). `Io` is what pipes and buckets may do; the machine itself uses `insert(fluid, mb, simulate)` and `extract(mb, simulate)`, which ignore it (so a kitchen sink fills its own OUTPUT tank). Also `fluid()`, `amount()`, `capacity()`, `space()`, `isEmpty()`, `accepts(fluid)`, `set(fluid, mb)`, `save(out, key)` / `load(in, key)` (`key` and `key_amount`), `encode()` / `decode(s)` and `listen(Runnable)`.

`FluidAccess` is the loader-neutral handler: tanks by index, `fluid`, `amount`, `capacity`, `valid`, `fill` and `drain` (per tank or across tanks; `drain(null, ...)` takes whatever the first tank holds), `drainable()`, `limit(canFill, canDrain)`, and `snapshot`/`restore`/`changed` for transactions. A `MachineTank` is one; `FluidAccess.of(tanks...)` joins several; implement it for a custom handler (return a `snapshot()` if aborted transactions should be undone).

`FluidSides` holds per-side fluid rules, separate from the item outputs: `fills(side)`, `drains(side)`, `pushes(side)`, `setFill`, `setDrain`, `setPush`, `set(fillMask, drainMask, pushMask)`, `on(access, side)`. Default: fill and drain on all six sides, push on none.

On a `MachineBlockEntity`: call `addTank(tank)` in the constructor. Then `tanks()`, `tank(i)`, `tankAccess()` (all tanks, no side rules), `fluidAccess(side)` (what pipes get: the tanks under `fluidSides()`; override it for a custom handler), `fluidSides()`, `tankMenuData()` and `fluidPushRate()` (mB per push, default 1000). Sides with `pushes` set push the tanks out every 8 ticks through `Transfer.pushFluid`. Tanks are saved in the Core layout, exposed on every loader by `Machines.expose`, synced to menus, and kept on the mined item through the `workshopcore:fluids` component (`MachineComponents.fluids`, "fluid_id@mB" per tank, comma separated). Infinite tanks are not saved. Disassembly spills them like the other contents: the fluid is lost.

Generators use the same two shapes. A lava generator burns from an input tank that pipes and buckets fill:

```java
public final MachineTank lava = addTank(MachineTank.builder(4000).only(Fluids.LAVA).io(MachineTank.Io.INPUT).build());
// in work(): if (lava.extract(burnMb, true) == burnMb) { lava.extract(burnMb, false); ... }
```

A water generator fills its own output tank, which pipes and buckets drain (and which `setPush` can push out):

```java
public final MachineTank water = addTank(MachineTank.builder(8000).only(Fluids.WATER).io(MachineTank.Io.OUTPUT).build());
// in work() or tick: water.insert(Fluids.WATER, 50, false);
```

On any other block entity (D10, a plain `BaseEntityBlock`): keep a `MachineTank` (and a `FluidSides` if you like), save it yourself, and register the type once from mod init:

```java
FluidTanks.expose(() -> SINK_BE, (be, side) -> be.sides.on(be.tank, side));
```

That registers `FluidStorage.SIDED` on Fabric, `Capabilities.Fluid.BLOCK` on NeoForge 26.x, `Capabilities.FluidHandler.BLOCK` on NeoForge 1.21.1 and `FLUID_HANDLER` (through `AttachCapabilitiesEvent`) on Forge 1.20.1. Return null for a side with no handler. `FluidTanks.find(be, side)` is what the loaders call. Only plain fluids go in or out (no NBT or components); Fabric amounts are converted at 81 droplets per mB.

`FluidTanks.useItem(level, pos, player, hand, access)` is the optional bucket and bottle helper: a filled bucket or water bottle empties into the tank, an empty bucket or glass bottle fills from it (1000 and 250 mB), respecting the filter and `Io`. It returns true if the click was used and false (PASS, so the click falls through) on both sides when the tank can neither take from nor give to that container. The client predicts from the filter and `Io` only (`FluidTanks.accepts` and `FluidTanks.gives`); the server makes the move. An infinite tank only fills empty containers. When the milk feature is on, the vanilla milk bucket fills and empties milk the same way; a milk bottle in `#workshopcore:milk_bottles` works at 250 mB, and an empty glass bottle fills with milk only if that tag has an item. `FluidAccess.drains(tank)` (default true; a `MachineTank` returns `io.drains()`) tells the client prediction which tanks may give. `FluidTanks.isContainer(stack)` is true for the buckets and bottles it handles. A `MachineBlock` with tanks does this itself: a used container is consumed, a refused one returns PASS so vanilla bucket placement still runs (a full water bucket next to a still places water, as on a plain infinite water block). Call `useItem` from a `MachineInteraction` or your own block's use method when the block is not a `MachineBlock`, or when you need a custom handler.

Menus: add `TankMenuData.of(access)` (or `machine.tankMenuData()`) on the server and a `SimpleContainerData(TankMenuData.count(tanks))` on the client. Five values per tank; read with `TankMenuData.fluid(data, tank)`, `amount`, `capacity` and `fill` (0..1).

#### Ownership, extras

`Ownership`: `owner()`, `setOwner`, `isPrivate()`, `setPrivate`, `isOwner(player)`, `toggle(player)` (owner only, callable from a menu packet) and `canOpen(player)`. Load and save it with the default keys or your own. On an `owned()` machine the owner is set on placement and on finishing; a private machine opens only for its owner or an `actorAllowed` player.

`MachineExtras.toMachine(chassisBe, machineBe)` runs after finishing, and `toChassis(machineBe, chassisBe)` after disassembly. `fromCoreItem(stack, chassisBe)` runs when the core goes on, and `toCoreItem(chassisBe, stack)` when the core comes off or drops, so data riding on the core item (Simple Machines' quarry drill) survives; Core then clears `extraData()`. Register it per core. A chassis block entity can be subclassed for keys of your own.

Machines not yet ported to `MachineBlockEntity` can still finish on a Core chassis. Register a core whose machine block's block entity implements `AssembledMachine`: when the screwdriver finishes the chassis, Core places the block and calls `fromChassis(MachineParts parts, ChassisBlockEntity chassis, Player player)` (player may be null). `MachineParts` is a public record of item ids: `core`, `board`, `drive` (the power part), `worktop`, `panels`, `upgrades` (in fitted order) and `energy`. The old chassis block entity is passed so its `extraData()` can be read; `MachineExtras.toMachine` is not called for these machines. `ChassisBlockEntity.parts()` and `MachineBlockEntity.parts()` return the same record. Disassembly of such machines stays with the mod for now.

`MachineCore.builder(...).keepEnergyOnDisassemble()` keeps the machine's energy in the chassis (`energy`) and gives it back when it is finished again. Off by default, as in Simple Machines.

#### Loot tables

`MachineLoot.builder("yourmod:grinder").properties(block.lootProperties()).height2().tool("pickaxe").survivesExplosion(true).components(...).rootKey("YourKey").json(format)` writes the machine loot table. In data generation, `tool(MachineBlock.lootTool(state))` takes the tool from the block's tags and properties; `toolFrom(mineable, requiresCorrectTool)` does the same from plain values. It also runs from the jar:

```
java -cp workshopcore.jar com.workshopcraft.workshopcore.machine.MachineLoot yourmod:grinder --props tier,panel [--height2] [--tool pickaxe|#ns:tag|none] [--any-tool] [--resources dir]... [--format 1.20.1|1.21|26.3] [--no-explosion] [--components a,b] [--root Key]
```

Without `--tool`, the command line looks for the block in a `mineable/<tool>.json` block tag under the resource dirs (`--resources`, default `src/main/resources`, `src/main/generated` and `src/generated/resources`, both `tags/block` and 1.20.1 `tags/blocks`) and requires that tool; it says so on stderr. `--any-tool` is for blocks that drop by hand (no `requiresCorrectToolForDrops`): it keeps the drop for every tool. `--tool none` or `--keep-parts` also turn the check off. The builder adds no tool unless you call `tool(...)` or `toolFrom(...)`. `--tool` (or `tool(...)`) adds `match_tool` on a tag: `pickaxe` means `#minecraft:pickaxes`. The pool has `survives_explosion`, like Simple Machines (`--no-explosion` or `survivesExplosion(false)` drops the machine from any explosion). `--format` picks the loot syntax; `--legacy` is short for 1.20.1 and `26.3` writes the 26.3 field names. The machine drops as one item keeping its parts and energy; contents spill. 26.x and 1.21.1 use `copy_components` (default: `workshopcore:energy`, `worktop`, `upgrades`, `drive`, `board`, `panels`, `fluids`). The `panels` component keeps a non-default panels item; a mod's own `MachineComponents` without it (the 6 argument constructor) gets the finish's default panels back. 1.20.1 uses `copy_nbt` with the root key (`WorkshopCore` by default), which the machine reads when placed. `copy_state` lists the given properties. A chassis needs a plain self-drop table; it adds its fitted parts itself.

Call `Machines.expose(...)` from mod init for every machine type, as before.

#### Migrating from alpha.1b

- Extend `ProcessMachine<R>`. `workTime` and `finishWork` become `findRecipe`, `recipeTime`, `outputs` and `consume`. `energyPerTick()` is now `energyPerStep()`.
- `Drive.run(machine, level, cost)` becomes `tryStep(machine, cost)`, and `level(machine)` becomes `gauge(machine)`. Drives take a `MachineBlockEntity`.
- `MachineUpgrade.speed(percent)` and `storage(percent)` become `extraHalfSteps`, `storageAdd` and `intakeAdd`. `speed()` and `storage()` on the machine are gone.
- `ChassisBlock`/`MachineBlock` property getters return `Property<String>`; use `coreValues()` and `panelValues()` for the lists.
- `Machines.expose`, `MachineBlock.builder` and `Assembly.disassemble` take `MachineBlockEntity` types.
- Menus: read `MachineMenuData` from `menuData()` (the shim keeps the old `data`).
- Loot: regenerate with `MachineLoot`; add `--tool pickaxe` to keep a pickaxe requirement.

#### Migrating from alpha.2

- `WorkBlockEntity` is gone. Extend `MachineBlockEntity` or `ProcessMachine<R>`.
- Fuel slots take only what the drive accepts (`Drive.acceptsFuel`). Before, any furnace fuel went in whatever the drive. `Drives.FUEL` is now a `FuelDrive` (same behaviour).
- `MachineComponents` has a `panels` type before `storageKey`. The old 6 argument constructor still works and leaves it null.
- `MachineMenuData.COUNT` is 9 (adds `MODE` and `INFO`). Menus that use the constant need no change. Fuel slots should switch from `Fuels.isFuel` to `MachineMenuData.acceptsFuel(data, level, stack)` in `mayPlace`.
- Loot tables gain `survives_explosion`, and the command line now picks the tool from the block's mineable tag. Regenerate, and pass `--any-tool` (or `--tool none`) for machines that should drop when mined by hand or with any tool. Add `workshopcore:panels` if you pass your own `--components`.
- Private machines now refuse a stranger's crank and screwdriver (disassembly and output toggles), not only the menu.
- Behaviour change since alpha.1 (for changelogs): a fully wound crank shows "Fully wound" instead of opening the menu. Sneak with an empty hand to open it.
- `allowNoBoard()` was not added: More Foods keeps the control board on its kitchen machines and no other consumer needs it.
- A firebox or crank machine no longer exposes energy.
- New `AssembledMachine` and `MachineParts`: a block entity that does not extend `MachineBlockEntity` gets its parts when a Core chassis is finished into it.
- `ProcessMachine` searches for a recipe again when an input count changes, not only the item, so counted recipes no longer stick on "no recipe" when a stack grows. `onInputChanged` also fires on count changes through `setItem`.

#### Migrating from alpha.3

- `MachineCore.builder(...).voltage(...)` defaults to LV and refuses NONE. Every Core machine is now rated, not only Simple Machines'. `Voltage.defaultRating` and `Drive.voltageRating()` are gone; a core that needs MV or HV says `.voltage(MV)`.
- A power part above the core's rating is refused at the power stage. An HV coupling no longer fits an LV core.
- The working voltage is the fitted coupling's level (an LV coupling on an MV core runs at LV and blows on MV), else the core's rating.
- `Overvoltage.IGNORE` and `CLAMP` are removed. Use `BLOW` (default) or `REFUSE`.
- Loader energy handlers now go through `receiveForeign`. Foreign energy is no longer always LV: by default it is judged per side on its 4 s average FE/t with 25% headroom (above 1250 overvolts an LV machine, above 10000 an MV one), after a 4 s grace period. Set `Voltage.foreignTier = Voltage.FOREIGN_LV;` for the old rule. See Voltage and Core config.
- Gearbox and engine machines take no energy at all (`maxIn` is 0 when the drive does not use energy and the machine does not produce).
- `pushEnergy` and `EnergyBuffer.pushToNeighbours` share the FE evenly between the sides that can take it, and rotate only over those. Before, they rotated over all six sides, so with three neighbours one got about 4 of 7 pushes. New loader hook `EnergyBuffer.probe` (installed by Core).
- `MachineComponents` has a `fluids` type before `storageKey`. The 7 and 6 argument constructors still work and leave it null (tanks are then not kept on the item).
- Loot: regenerate with `MachineLoot` so `workshopcore:fluids` is copied, or add it if you pass your own `--components`.
- New: `MachineTank`, `FluidAccess`, `FluidSides`, `FluidTanks`, `TankMenuData`, `Assembly.tryFit`, `MachineMenuData.overvoltage`.

#### Migrating from alpha.4

- `MachineCore.builder(...).overvoltage(...)` is no longer BLOW when you leave it out. An unset core follows `CoreConfig.overvoltage()` (`overvoltage` in `config/workshopcore-server.properties`, default BLOW, or REFUSE). A core that calls `.overvoltage(BLOW)` or `.overvoltage(REFUSE)` keeps that choice even if the config changes. `CoreConfig.overvoltage()` is the public getter. An invalid config value is clamped to BLOW, with a log warning.
- Saved machine and chassis part ids are remapped through `PartAliases` on load, on every loader, including when the old id is still a registered alias item (Fabric). With `sm_legacy_aliases` on, Core registers the Simple Machines control board, panels and worktop ids itself. For any other leftover id, call `PartAliases.register(oldId, newId)` from mod init.
- A refused bucket or bottle on a `MachineBlock` with tanks now PASSes through to vanilla item use on both sides, so a full bucket can still place water next to a still. `MachineBlock` handles tanks itself; `FluidTanks.isContainer` is the bucket and bottle check.
- New feature `milk` and `CoreFluids.milk()`: a shared milk fluid for More Foods' Milk Churn and the Simple Machines Milker. Request it in metadata. See Feature requests.


#### Migrating from alpha.5

- New feature `dolly` and item `workshopcore:dolly`. Request it in metadata. See Feature requests. Simple Barrels should drop its own dolly as described there. Simple Machines should tag its machine blocks (and their items, if the recipe should unlock from them) in `#workshopcore:dolly_carryable`.

#### Migrating from alpha.6

- Hook lookup is now most-specific wins (block implementation, then exact block, then tag, then predicate; ties use the most recent registration). A `Dollies.register(Supplier<Block>, handler)` overload resolves the block at pickup.
- `DollyCarryable.allowUnbreakable()` defaults to false. Tagged unbreakable blocks (destroy speed below 0) are refused unless the hook opts in. Simple Machines should set this on portal_field and return_rift if those must be carryable.
- The default empty-before-remove also drains generic fluid storage (capabilities / Fabric FluidStorage) and Core `FluidTanks`, so a non-Container tank such as a Big Vat is cleared.
- A loaded dolly renders the carried block. On 1.20.1 this is a `workshopcore:loaded` model override.
- `Interactions.back` maps a subclass `InteractionResult` onto 1.20.5–1.21.1 `ItemInteractionResult`.
- Fabric alias items (`simplebarrels:dolly` and Simple Machines legacy ids) resolve the target from the item registry at conversion time, and skip the swap if the target is still missing, instead of crashing.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.7

- The dolly item model now uses vanilla block textures so it no longer appears as a flat red placeholder in first person or on the hotbar: `minecraft:block/iron_block` for the frame and handle, `minecraft:block/smooth_stone` for the bed plate, and `minecraft:block/black_concrete` for the wheels. The particle texture is `minecraft:block/iron_block`.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.8

- A loaded dolly now applies the same item display transform to the carried block as the dolly model, so the block sits on the toe plate in third person, first person, GUI, ground, fixed and head.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.9

- `MachineBlock` now returns `InteractionResult.PASS` when the held item is a dolly (`Dollies.isDolly`, including `#workshopcore:dolly`), before screwdriver, bucket, menu or empty-hand handling. Vanilla then calls the dolly's `useOn`: a loaded dolly places against the clicked face, and an empty dolly picks up the machine if it is carryable. Pickup still works from either half of a two-block machine.
- On 1.20.5-1.21.1 that `PASS` is mapped by `Interactions.item` to `ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION`, so the menu is not opened. Do not return `TRY_WITH_EMPTY_HAND`.
- On Forge 1.20.1, `simplebarrels:dolly` is aliased to `workshopcore:dolly` with `ForgeRegistry.addAlias` (so `/give` and live lookups work) and remapped in existing worlds through `MissingMappingsEvent`. Core does not register an item in Simple Barrels' namespace, so there is no prefix warning if Simple Barrels 3.0.0 is also loaded. If Simple Barrels still registers the old id, the alias is skipped.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.10

- On Forge 1.20.1, `/give simplebarrels:dolly` now resolves to `workshopcore:dolly`. `ForgeRegistry.addAlias` alone does not update the vanilla holder map that commands use, so Core also binds the existing `workshopcore:dolly` holder under the old id during the item `RegisterEvent` (lowest priority, while the registry is still unlocked). It still does not register an item in Simple Barrels' namespace. `MissingMappingsEvent` remaps in existing worlds are unchanged. A skipped alias is logged once.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.


#### Migrating from alpha.11

- New optional features `uranium` and `salt`. Request them in metadata like `dolly`. See Feature requests for items, recipes, tags and the salt furnace remainder.
- `morefood:item_salt` aliases to `workshopcore:salt` when `salt` is on, including the Forge 1.20.1 holder bind so `/give` works. Core does not register an item in More Foods' namespace.
- Always-on radiation API: `Radiation.apply`, `Radiation.profile`, `RadiationProfiles.register`, default and none profiles. See Feature requests.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.12

- The salt alias is `morefood:item_salt` (More Foods' real mod id), not `morefoods:item_salt`. The lang key and the Fabric alias model path follow the same namespace.
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Migrating from alpha.13

- Mixin apply fixes: on 26.x, `FoodData.tick` calls `ServerPlayer.heal` (twice: saturation regen and normal regen), not `Player.heal`. The furnace `burn` invoke on 1.21.1 NeoForge includes an extra `AbstractFurnaceBlockEntity` argument. `BaseContainerBlockEntity.setItem` is a 3-arg method only on NeoForge 26, and furnaces override `setItem` without calling super, so the remainder intercept is also on `AbstractFurnaceBlockEntity`. `BaseContainerBlockEntityMixin` is not applied on 1.20.1, where those methods live on the furnace itself.
- On 1.20.1, the Forge and old Fabric `c:` copies of the uranium and salt item tags no longer include a pointer to themselves (that cycle overflowed datapack load).
- Depend on `[1.0.0-alpha.14,2.0)` and refresh dependencies.

#### Energy and transfer

`EnergyBuffer(capacity, maxIn, maxOut, onChange)`: public `capacity`, `maxIn`, `maxOut`, `energy`; `receive`, `extract`, `use`, `pushTo`, `pushToNeighbours` (shared evenly between neighbours that take energy), `permille`, `load` and `save`. The static hooks `EnergyBuffer.pusher`, `EnergyBuffer.probe` (simulated insert) and `EnergyBuffer.lookup` are installed by the loader. There are no cables.

`Transfer` has the same hook shape as Simple Machines' `pipe.Transfer`: `lookup`, `mover`, `probe`, `fluidLookup`, `fluidMover`, `fluidProbe`, `itemFluid` and `invalidator`, with `push`, `pull`, `pushFluid` and `pullFluid` helpers. Fluid amounts are in mB.

| Loader | Machine items | Machine energy | Tanks | Transfer backend |
|---|---|---|---|---|
| NeoForge 26.x | `Capabilities.Item.BLOCK` (`WorldlyContainerWrapper`) | `Capabilities.Energy.BLOCK` (FE) | `Capabilities.Fluid.BLOCK` | `ResourceHandler` transfer API |
| NeoForge 1.21.1 | `Capabilities.ItemHandler.BLOCK` (`SidedInvWrapper`) | `Capabilities.EnergyStorage.BLOCK` (FE) | `Capabilities.FluidHandler.BLOCK` | `IItemHandler` / `IFluidHandler` |
| Forge 1.20.1 | `MachineBlockEntity.getCapability` (`SidedInvWrapper`) | `ForgeCapabilities.ENERGY` (FE) | `FLUID_HANDLER` (plain block entities through `AttachCapabilitiesEvent`) | `IItemHandler` / `IFluidHandler` |
| Fabric (all) | Fabric's `Container` fallback | Team Reborn Energy `EnergyStorage.SIDED` fallback | `FluidStorage.SIDED` fallback | Fabric Transfer API (81 droplets = 1 mB) |

On Fabric, Team Reborn Energy is bundled inside the Workshop Core jar (3.0.0 on 1.20.1, 4.1.0 on 1.21.1, 5.0.0 on 26.x) and `fabric.mod.json` depends on it, as Simple Machines does. Consumers do not need to add it unless they call its API themselves.

Fuel: `Fuels.isFuel(level, stack)`, `Fuels.burnTime(ServerLevel, stack, blockEntity)`, `Fuels.isSolid(level, stack)` (fuel that is not a bucket and leaves no remainder), `Fuels.hasRemainder(stack)` and `Fuels.consume(stack)` work on every version, from Simple Machines' sources: the `cooking_fuel` item component on 26.3, level fuel values on 1.21.2 to 26.2 (NeoForge's burn time, which reads its data map), NeoForge and Forge burn times on 1.21.1 and 1.20.1, and Fabric's `FuelRegistry` there.

## Version differences

The public classes and method names are the same on every target. A few signatures, hook mechanisms, and datapack file paths differ where the game API has no equivalent. 26.1.2 behaviour is unchanged from 0.6.0.

### 26.2 and 26.3

These are internal renderer and reload differences only. Calling code that uses `Backdrops`, `Haze`, `HazardProtection`, `HazardDamage`, or `Screwdrivers` does not need to change.

- 26.2 uses newer GPU primitive, buffer-slice, and render-pass APIs inside `BackdropRenderer`.
- 26.3 removes `Block.codec()`, so `ChassisBlock` and `MachineBlock` only override it below 26.3. Fuel uses the `cooking_fuel` component.
- 26.3 moves those rendering types to `com.mojang.renderpearl` packages, uses `pose.rotate` and compiled pipelines, and on Fabric scans backdrop and hazard datapacks through `ResourceScan` because vanilla no longer exposes `SimpleJsonResourceReloadListener.scanDirectory`. Cloud hiding on Fabric 26.3 hooks `CloudRenderer` instead of `LevelRenderer.addCloudsPass`.

### 1.21.1

- `HazeClient` has no `FogData` / `GuiGraphicsExtractor` API. Consumers that hook haze themselves should use `nearPlane`, `farPlane`, `fogRed`, `fogGreen`, `fogBlue`, and `renderTint(GuiGraphics, DeltaTracker)`. Workshop Core already does this on NeoForge via `ViewportEvent` and `RegisterGuiLayersEvent`. Fabric draws the tint via `HudRenderCallback` and hooks fog planes and colour through `FogRenderer.setupFog` / `setupColor` mixins.
- `KeepToolRecipe` is a `CraftingRecipe` with an `ItemStack` result and `Registration.serializer`, not the 26.x `NormalCraftingRecipe` / `ItemStackTemplate` shape. The recipe id is still `workshopcore:crafting_shapeless_keep_tool`.
- Commands check `source.hasPermission(2)` instead of `Permissions.COMMANDS_GAMEMASTER`.
- `Ids.of(ResourceKey)` uses `location()` instead of `identifier()`.
- Networking still uses `CustomPacketPayload` and `StreamCodec`. Fabric registers payloads on `PayloadTypeRegistry.playS2C()`, reload listeners on `ResourceManagerHelper`, and world events on `ServerWorldEvents` / `ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD`. NeoForge uses `AddReloadListenerEvent` and `RegisterPayloadHandlersEvent`.
- Machines: `ChassisBlock` overrides `useItemOn` with the 1.21.1 `ItemInteractionResult` signature and both machine blocks force `RenderShape.MODEL`. Fuel comes from `getBurnTime(RecipeType.SMELTING)` on NeoForge and `AbstractFurnaceBlockEntity.getFuel()` on Fabric.

### 1.20.1

Everything in the 1.21.1 list applies, with these further differences:

- There is no `DeltaTracker`. `HazeClient.renderTint` takes `(GuiGraphics, float partialTick)`.
- Packets keep the same record types, `type()`, and `handle()`, and `BackdropNetworking.setHooks` / `HazeNetworking.setHook` still take `CustomPacketPayload`. Vanilla 1.20.1 has no `CustomPacketPayload` or `StreamCodec`, so Workshop Core ships a stand-in payload type and the packet classes have `write` / `read` (`FriendlyByteBuf`) instead of `STREAM_CODEC`. Forge sends them on a `SimpleChannel`; Fabric sends them with `ServerPlayNetworking` and an `Identifier` plus buffer.
- `KeepToolRecipe` uses the 1.20.1 serializer shape (`fromJson` / `fromNetwork` / `toNetwork`, `CraftingContainer`, `RegistryAccess`) and carries the recipe id on the recipe.
- `Screwdrivers.alias` on Forge remaps through `MissingMappingsEvent`. `Screwdrivers.convert` copies count and NBT onto a new stack rather than calling `transmuteCopy`. Gear wear calls `ItemStack.hurtAndBreak` with `broadcastBreakEvent`.
- Datapack paths are the 1.20.1 names: `data/*/recipes`, `data/*/advancements`, `data/*/tags/items`, `data/*/tags/blocks`. Item model definitions under `assets/*/items/` are not used; the handheld model stays at `assets/workshopcore/models/item/screwdriver.json`. The screwdriver recipe uses `{ "tag": "c:iron_ingots" }` on Fabric and `{ "tag": "forge:ingots/iron" }` on Forge. The Fabric tag is shipped with `minecraft:iron_ingot` and optional pointers at `#forge:ingots/iron` and `#c:ingots/iron`.
- Machines: Forge exposes items and energy through `MachineBlockEntity.getCapability` (cached in `ForgeMachines.Caps`) and does not need `Machines.expose`. Stack matching uses `isSameItemSameTags`.
- Use `Ids.of(namespace, path)` instead of `Identifier.fromNamespaceAndPath` if you need a version-safe constructor. On 1.20.1 that helper uses `new ResourceLocation` (the static factory is a later Mojang method; Forge 47.4 backports it, Fabric does not). `FileToIdConverter` is also missing on Fabric 1.20.1, so Workshop Core ships a small copy for datapack scans.

### Known gaps

- On Fabric 1.21.1 and 1.20.1, warp transitions fade but the warp streaks do not render.
- On 1.21.1 (Fabric and NeoForge) and 1.20.1 Fabric, custom sky gradients render much darker than on 26.x. The purple test gradient looks nearly black.
- Connected textures are only checked in game on 26.1.2. The other eight targets compile against each version's model API but have not been run yet.
- 0.7.0 and earlier Forge 1.20.1 jars have no `pack.mcmeta`, so Forge logs "Missing metadata in pack mod:workshopcore" and skips the mod's resources, which also hides the screwdriver model. Fixed in 0.8.0; `check-jars.sh` now checks for it.
- Machines: alpha.3 was run in game on 26.1.2 NeoForge (full set: fuel drives, fuel slot filter, result slots, panels on the item, private crank and screwdriver, redstone mode, particles, keepEnergyOnDisassemble, core item extras, explosions, loot tool, menu INFO, energy push, AssembledMachine), 26.1.2 Fabric (core subset), 26.2 NeoForge (assemble, mine, re-place), 1.20.1 Forge (assemble, mine, re-place) and 1.21.1 NeoForge (boot, parts and recipes load). 26.3 NeoForge was run as a server only. 1.21.1 Fabric, 26.2 Fabric, 26.3 Fabric and 1.20.1 Fabric are only compile checked. alpha.4 (fluid tanks, rated cores, REFUSE, foreign voltage averaging and config, even energy push) is compile checked on all 10 targets and not yet run in game.
- The 0.6.1 Forge 1.20.1 jar is missing the mixin refmap reference and fails on a production client. Fixed in 0.7.0; bundle 0.7.0 or later on Forge 1.20.1.
- The 1.20.1 Forge dedicated server is verified. A production 1.20.1 Forge client has not been tested yet.

## Maven coordinates

Builds are published to the local Maven folder `/workspace/mods/workshopcore-maven`.

- Group: `com.workshopcraft.workshopcore`
- Artifact id: `workshopcore-<loader>-<minecraft>`
- Version: the library version, for example `1.0.0-alpha.14`

Loaders are `fabric`, `neoforge` or `forge`. Pick the artifact that matches your game version and loader:

- `com.workshopcraft.workshopcore:workshopcore-fabric-26.1.2:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-neoforge-26.1.2:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-fabric-1.21.1:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-neoforge-1.21.1:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-fabric-1.20.1:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-forge-1.20.1:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-fabric-26.2:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-neoforge-26.2:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-fabric-26.3:1.0.0-alpha.14`
- `com.workshopcraft.workshopcore:workshopcore-neoforge-26.3:1.0.0-alpha.14`

1.0.0-alpha.14 is built for all ten targets. It keeps the alpha.13 salt alias `morefood:item_salt` and fixes the radiation food-regen and salt-furnace mixins so they apply on every loader (see "Migrating from alpha.13"). Start the range at `1.0.0-alpha.14` once you move to it. 0.8.0 stays available for mods that have not moved to the 1.0 machine API.

Repository:

```kotlin
repositories {
    maven {
        url = uri("/workspace/mods/workshopcore-maven")
    }
}
```

## Fabric (include)

```kotlin
dependencies {
    modImplementation("com.workshopcraft.workshopcore:workshopcore-fabric-26.1.2:1.0.0-alpha.14")
    include("com.workshopcraft.workshopcore:workshopcore-fabric-26.1.2:1.0.0-alpha.14")
}
```

Swap `26.1.2` for your game version (`1.20.1`, `1.21.1`, `26.2`, `26.3`).

## NeoForge and Forge (jarJar)

Use a version range so that if several mods bundle Workshop Core, the newest copy wins:

```kotlin
dependencies {
    jarJar(implementation("com.workshopcraft.workshopcore:workshopcore-neoforge-26.1.2") {
        version {
            strictly("[1.0.0-alpha.14,2.0)")
            prefer("1.0.0-alpha.14")
        }
    })
}
```

On Forge 1.20.1 the artifact is `workshopcore-forge-1.20.1` and the same `jarJar` block applies.

While 1.0 is in alpha, start the range at `1.0.0-alpha.14`: Maven orders `1.0.0-alpha.14` below `1.0`, so `[1.0,2.0)` rejects the alphas. Use the same lower bound in the `workshopcore` dependency of `mods.toml`. Widen or raise the range when you start using a new API, and keep the upper bound below the next major version you are not compatible with.
