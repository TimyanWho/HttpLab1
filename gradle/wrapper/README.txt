This project includes a small Java bootstrap launcher at gradle-wrapper.jar.
Its source is kept in gradle/wrapper-bootstrap-src. It reads gradle-wrapper.properties,
downloads the pinned Gradle distribution if needed, verifies the configured SHA-256,
extracts it under the user's Gradle cache, and forwards the original Gradle command.
