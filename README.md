# play3-maven-plugin

Maven plugin for Play Framework 3.0.x.

It provides the Play 2.x plugin goals ported to Play 3: routes compilation,
template compilation, asset compilation (Less, CoffeeScript, Closure), Ebean
entity enhancement (`ebean-enhance`), `dist`, `dist-exploded`, `start`, `stop`
and dev-mode `run`.

## Coordinates

| Artifact | Coordinates |
|---|---|
| Parent | `io.github.xptm1219.play3-maven-plugin:play3:1.0.0-SNAPSHOT` |
| Plugin | `io.github.xptm1219.play3-maven-plugin:play3-maven-plugin:1.0.0-SNAPSHOT` |
| Provider API | `io.github.xptm1219.play3-maven-plugin:play3-provider-api:1.0.0-SNAPSHOT` |
| Providers | `io.github.xptm1219.play3-maven-plugin:play3-providers:1.0.0-SNAPSHOT` |
| Play 3.0 provider | `io.github.xptm1219.play3-maven-plugin:play3-provider-play30:1.0.0-SNAPSHOT` |
| Source position mappers | `io.github.xptm1219.play3-maven-plugin:play3-source-position-mappers:1.0.0-SNAPSHOT` |
| Source watcher API | `io.github.xptm1219.play3-maven-plugin:play3-source-watcher-api:1.0.0-SNAPSHOT` |
| Source watchers | `io.github.xptm1219.play3-maven-plugin:play3-source-watchers:1.0.0-SNAPSHOT` |

## Build

Requires Maven 3.9+ and Java 17+.

```
mvn clean install
```

## License

Apache License 2.0. See `LICENSE`.

## References

* [Play2 Maven plugin Github repo](https://github.com/play2-maven-plugin/play2-maven-plugin)
* [Playframework Github](https://github.com/playframework/playframework)
