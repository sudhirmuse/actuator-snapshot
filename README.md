# Actuator Snapshot

A Java 21 CLI for capturing selected Spring Boot Actuator endpoints into redacted JSON snapshots and comparing application state over time or across environments.

## Safety defaults

- Captures only `health` and `info` unless endpoints are explicitly selected.
- Performs only HTTP `GET` requests.
- Redacts password, secret, token, credential, cookie, and key fields recursively.
- Reads authentication values from environment variables, keeping secrets out of shell history.
- Applies request and overall HTTP timeouts.

## Build

```bash
./gradlew build
```

## Capture

```bash
java -jar build/libs/actuator-snapshot.jar capture \
  --url http://localhost:8080/actuator \
  --output before.json

java -jar build/libs/actuator-snapshot.jar capture \
  --url https://service.example/actuator \
  --endpoints health,info,metrics \
  --bearer-env ACTUATOR_TOKEN \
  --output production.json
```

Basic authentication can be supplied through an environment variable containing `username:password`:

```bash
java -jar build/libs/actuator-snapshot.jar capture --url ... --basic-env ACTUATOR_BASIC --output snapshot.json
```

## Compare

```bash
java -jar build/libs/actuator-snapshot.jar compare before.json after.json
java -jar build/libs/actuator-snapshot.jar compare --json --ignore '**.timestamp,**.uptime' before.json after.json
java -jar build/libs/actuator-snapshot.jar compare --fail-on-change before.json after.json
```

Exit statuses: `0` success/no gated change, `2` input or network error, `3` differences with `--fail-on-change`.

## License

Licensed under the Apache License, Version 2.0. See [LICENSE](LICENSE).
