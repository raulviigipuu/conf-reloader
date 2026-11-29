# conf-reloader

Java 25 demo application that watches a `.properties` configuration file with `WatchService` and reloads changes at runtime without restarting.

## Requirements

- Java 25+ (Gradle wrapper is included)

## Configuration loading order

1. Environment variable: `APP_CONF`
2. Command-line argument: `--conf=<path>`
3. Default location: `src/main/resources/config.properties`

## Run

First copy the sample configuration file:

```bash
cp src/main/resources/config.properties ./config.properties
```

Start the application using one of the commands below, then edit `./config.properties` to see configuration reloads logged without restarting.

### Gradle run

Using an environment variable:

```bash
# Linux / macOS
export APP_CONF=./config.properties && ./gradlew run
```

```bat
:: Windows CMD
set APP_CONF=.\config.properties
gradlew.bat run
```

Using a command-line argument:

```bash
./gradlew run --args=--conf=./config.properties
```

### Fat JAR

Build the executable JAR (`build/libs/conf-reloader.jar`):

```bash
./gradlew jar
```

Run with an environment variable or command-line argument:

```bash
export APP_CONF=./config.properties && java -jar build/libs/conf-reloader.jar
```

```bash
java -jar build/libs/conf-reloader.jar --conf=./config.properties
```

## Tests & coverage

Run the JUnit test suite and generate the JaCoCo coverage report:

```bash
./gradlew test
```

Run the full verification suite (tests + JaCoCo minimum 80% coverage check):

```bash
./gradlew check
```

The HTML coverage report is generated at `build/reports/jacoco/test/html/index.html` (and test results at `build/reports/tests/test/index.html`).

## Other Gradle tasks

Count lines of code:

```bash
./gradlew lineCount
```

Check for dependency updates:

```bash
./gradlew dependencyUpdates
```
