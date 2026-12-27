# Contributing

[繁體中文](CONTRIBUTING.md) | **English**

## Reporting a problem

Fill in the form under [Issues](https://github.com/laqian2/RandomScenery/issues/new/choose). If there was an error, include that part of `logs/latest.log`.

## Building

You need JDK 25 and Maven.

```
mvn package
```

The result is `target/RandomScenery.jar`.

## Where things are

| Path | Contents |
| --- | --- |
| `src/main/java/me/qian2/scenery/` | The code |
| `src/main/java/me/qian2/shared/` | Shared by all Random plugins. The master copy is in [RandomEvents](https://github.com/laqian2/RandomEvents), so please do not change it here |
| `src/main/resources/` | Default settings |
| `release/` | Read by the updater. Please do not edit by hand |

## Before you change things

- Use only what both Paper and Spigot have. Only `Noise.java` touches server internals. It is the same on both, and everything must keep working when it finds nothing.
- Only touch newly generated chunks. Generation runs on background threads, so never load chunks or wait for the main thread there.
- Write new text as "Chinese | English".
- Contributions are licensed under [GPL v3](LICENSE).
- Documents come in Chinese and English pairs. Change both.
