# BHop 1.0.20 source build

- Java toolchain/release: 25
- Paper API: 26.3 build 278
- Run from this directory: `gradle clean build`
- Movement checks: `gradle verifyMovement` (also wired into `check`)
- Expected JAR: `build/libs/BHop-1.0.20.jar`

When copying into the `mine-bhop` repository, extract at the repository root and keep the existing `.github/workflows` directory. In the upload-artifact step, use `build/libs/BHop-1.0.20.jar` or `build/libs/BHop-*.jar`.
