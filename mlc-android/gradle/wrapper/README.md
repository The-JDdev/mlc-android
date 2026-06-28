# Gradle wrapper jar

This project does not ship the `gradle/wrapper/gradle-wrapper.jar` binary in
source control. Two ways to obtain it:

## Option 1 — Let Android Studio generate it

Open the project in Android Studio. It will detect the missing wrapper jar
and offer to download it. Click "OK" and the file will be created at
`gradle/wrapper/gradle-wrapper.jar`.

## Option 2 — Generate from CLI

```bash
# If you have a local Gradle install:
gradle wrapper --gradle-version 8.9

# Or download manually:
curl -L -o gradle/wrapper/gradle-wrapper.jar \
  https://github.com/gradle/gradle/raw/v8.9.0/gradle/wrapper/gradle-wrapper.jar
```

The `gradle-wrapper.properties` file in the same directory is already configured
for Gradle 8.9.
