![Elib banner](https://raw.githubusercontent.com/Elpu7/Elib/refs/heads/master/common/src/main/resources/assets/elib/elib_banner.png)

<p align="center">
  <img alt="Fabric supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/fabric_vector.svg">
  <img alt="NeoForge supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/neoforge_vector.svg">
  <img alt="Quilt supported" height="56" src="https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/cozy/supported/quilt_vector.svg">
</p>

<p align="center">
  <a href="https://github.com/Elpu7/Elib/actions/workflows/ci.yml"><img alt="CI status" src="https://github.com/Elpu7/Elib/actions/workflows/ci.yml/badge.svg"></a>
</p>

Elib is a tiny client-side configuration library for mods. Used specifically in my (Elpu's) mods.

## Features

- Shared configuration tools for Minecraft mods
- Quick access from Minecraft’s Options menu
- ModMenu support
- Centralized translations for supported mods, with 20 languages
- Elib also provides some QoL features (configurable):
  - **Fog** has separate visibility controls for distance, environment, water, lava, and powder snow.
  - **Effects** lets you hide the visuals from Darkness and the carved pumpkin mask.
- Client-side only

## Requirements

### Fabric

- [Fabric API](https://modrinth.com/mod/fabric-api)
- [Mod Menu](https://modrinth.com/mod/modmenu) (optional)

### NeoForge

- None

### Quilt

- [Mod Menu](https://modrinth.com/mod/modmenu) (optional)

## For Developers
See [the documentation](https://github.com/Elpu7/Elib/wiki)

### Testing with Easy Freecam and PieChart

Keep the three checkouts next to one another as `Elib`, `Easy-freecam` and `PieChart`. From Elib, run `./gradlew :fabric:runClient -PwithCompanionMods`. Use `:quilt:runClient` or `:neoforge:runClient` for the other loaders.

Gradle builds the matching local JARs and loads them together with Elib. If the run's `mods` folder contains manually installed copies of these mods, move those copies out before running.

### Publishing to Maven

Set `Elpu7Username` and `Elpu7Password` in the Elib checkout’s ignored `maven.local.properties` file. Use your Maven publishing token as the password and restrict the file to your account with `chmod 600 maven.local.properties`.

Run `./gradlew --no-daemon build publishAllPublicationsToElpu7Repository` from the Elib checkout. The `ELPU7_MAVEN_USER` and `ELPU7_MAVEN_TOKEN` environment variables can still supply credentials for a single session. Local `file:` staging requires no credentials.
