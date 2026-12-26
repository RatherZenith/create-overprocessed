# Create: Overprocessed

An addon mod for [Create](https://github.com/Creators-of-Create/Create) (机械动力) that adds new
processing machines built on top of **Create's own public processing APIs**.

## Target

| | |
|---|---|
| Minecraft | 1.20.1 |
| Loader | Forge `47.4.10` |
| Create | `6.0.8` (dev build `6.0.8-289`) |
| Java | 17 |
| Build | ForgeGradle `6.0.6` + Gradle `8.1.1` |
| Mappings | Official (Mojang) |
| Mod ID | `createoverprocessed` |
| Group | `io.github.ratherzenith` |
| Author | `ZR4U` |

## Build

This project needs **JDK 17**. If Gradle does not find it automatically, uncomment
`org.gradle.java.home` in `gradle.properties` and point it at your JDK 17 install.

```powershell
$env:JAVA_HOME='C:\Program Files\Microsoft\jdk-17.0.17.10-hotspot'
.\gradlew.bat build
```

The finished jar lands in `build/libs/`.

## Run a dev client

```powershell
$env:JAVA_HOME='C:\Program Files\Microsoft\jdk-17.0.17.10-hotspot'
.\gradlew.bat runClient
```

## Layout

```
src/main/java/com/createoverprocessed/   mod source
src/main/resources/META-INF/mods.toml    mod metadata + Create dependency declaration
src/main/resources/                      pack.mcmeta, mixin config
```

## Create integration notes

- Development dependency on Create comes from the official Maven
  (`https://maven.createmod.net`), pinned in `gradle.properties`.
- The run configurations enable `mixin.env.remapRefMap` so Create's mixin refmap is remapped
  in the dev environment (required, see the official wiki).
- Production dependency on Create is declared in `mods.toml` (`versionRange="[6.0.8,6.1.0)"`).

### Official references

- Depending on Create (Forge 1.20.1):
  https://wiki.createmod.net/developers/depend-on-create/forge-1.20.1
- Create developer docs: https://wiki.createmod.net/developers
