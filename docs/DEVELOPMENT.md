# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

`runAllGameTests` includes the Fabric production client suite and the NeoForge integrated-world client suite. Dedicated-server GameTests are disabled because this library is client-only. The NeoForge client prepares a separate, muted options file through the conventions task rather than copying the owner's settings.

A recorded run films `HudRendererLibShowcase` (in `fabric/src/recording`) and skips the checks of the client GameTests. The library draws nothing by itself, so `DemoElements` adds two elements for the film.

## Releasing

- The release workflow publishes two Modrinth versions to the same project. The Fabric artifact uses `mod_version` as its version number and synchronizes the project metadata and icon. The NeoForge artifact uses `<mod_version>-neoforge`, runs after the Fabric publication, and reuses the resolved project id
- NeoForge dependencies for Modrinth are declared in `.modrinth/neoforge-dependencies.json`, and Fabric ones are inferred from `fabric/src/main/resources/fabric.mod.json`
- Existing Fabric or NeoForge version numbers are skipped independently
- If an existing Modrinth project icon must change and Modrinth rejects the icon replacement, the Fabric publication fails after version upload and the NeoForge job does not run
- If neither Maven coordinate already exists and all four Central and signing secrets documented in [PUBLISHING.md](PUBLISHING.md) are configured, the workflow uploads both coordinates before finalizing one Central deployment
