# StackAnvil ViaVersion

This fork adds Minecraft 26.4 (protocol 778) to ViaVersion. A 26.4 client can join 26.3 and older servers. Upstream ViaVersion supports up to 26.3.

## Use the release

Releases are tagged `v<upstream version>-stackanvil.<n>`. JitPack builds each tag:

```kotlin
repositories {
    maven("https://jitpack.io")
}

dependencies {
    implementation("com.github.StackAnvil.ViaVersion:viaversion-common:v5.12.4-stackanvil.1")
}
```

JitPack publishes `viaversion-api`, `viaversion-common`, `viaversion-bukkit`, `viaversion-velocity` and `viaversion` (the universal plugin). The GitHub release also attaches the universal plugin JAR.

## Known limits

- **Online-mode servers.** 26.4 replaced the RSA key exchange with X25519 and signs a different server ID with Mojang. A packet translator cannot answer either side. When a 26.3 or older server asks for encryption, the 26.4 client gets a disconnect message. Offline-mode servers, proxy-forwarded backends and ViaBedrock connections log in normally.
- **Compression on server platforms.** 26.4 clients send `options_applied` before they turn on their own compression. A 26.3 server that has already enabled compression cannot read that packet. Client-side platforms such as ViaFabricPlus and ViaProxy are not affected. On a server platform, disable compression on the backend or let a proxy handle it.
- **Serverbound `cancel_use_item`.** 26.3 has no equivalent, so the packet is dropped. The vanilla 26.4 client does not send it.

## Update the mappings

The mapping files come from [ViaVersion/Mappings](https://github.com/ViaVersion/Mappings). Generate `mappings-26.3to26.4.nbt`, `identifiers-26.4.nbt` and `identifier-table.nbt` with `MappingsOptimizer 26.3 26.4`, then copy them into `common/src/main/resources/assets/viaversion/data/`.

`block-sound-set-registry-26.4.nbt` and `dispense-behavior-registry-26.4.nbt` hold the 26.4 vanilla registry entries. Each file is an uncompressed NBT compound that maps `minecraft:<id>` to the entry from the server data pack in `data/minecraft/block_sound_set/` and `data/minecraft/dispense_behavior/`.

## Release

1. Set `projectVersion` in `gradle.properties` to the release version.
2. Run `./gradlew build`.
3. Commit, tag `v<version>`, and push the tag.
4. Create a GitHub release for the tag and attach `build/libs/ViaVersion-<version>.jar`.
5. Open `https://jitpack.io/com/github/StackAnvil/ViaVersion/<tag>/build.log` to start and check the JitPack build.
