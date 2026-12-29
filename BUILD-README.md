# BHop 1.0.17 — latency adaptation

## GitHub Actions / Gradle

These build files belong in the repository root, at the same level as `src/` and `tests/`.
The workflow can run:

```sh
gradle clean build
```

Use Java 25 in GitHub Actions. The Paper API is pinned to `26.3.build.278-stable`.
The resulting plugin JAR is written to `build/libs/BHop-1.0.17.jar`.

`build` also runs `verifyMovement`, the source archive's executable movement/audio/latency checks.
Residence and Towny remain optional server plugins. The Residence bridge is reflective, so its
API JAR is not required on the Gradle compile classpath.

## Applying this patch

Extract/merge the archive directly into the root of the `mine-bhop` repository. The root must
contain `build.gradle`, `settings.gradle`, `src/`, and `tests/`. Then run the existing GitHub
Actions workflow again. Keep your existing workflow file; this archive does not replace it.
