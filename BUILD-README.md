# Build BHop 1.0.19

1. Copy the contents of this archive into the root of your `mine-bhop` repository.
2. Keep your existing `.github/workflows` folder, but update the artifact upload path from `build/libs/BHop-1.0.18.jar` to `build/libs/BHop-1.0.19.jar` (or use `build/libs/BHop-*.jar`).
3. Run `gradle clean build` using Java 25.

Expected JAR: `build/libs/BHop-1.0.19.jar`.

The `verifyMovement` checks are wired into Gradle `check` and run during `build`.
