# Lab 12 evidence

Variant 1: `BookService` in `kz.iitu.spring_lab_01.catalog`.
The branch required by the variant is archiving a book that is already archived.
The extra requirement is a `@ParameterizedTest` with three author queries.

## `./mvnw verify`

Final run (after the extra branch test), summary line:

```
Tests run: 26, Failures: 0, Errors: 0, Skipped: 1
```

`BUILD SUCCESS`. The skipped test is `BookApiIntegrationTest` (see Docker below).
The earlier `./mvnw clean verify`, before the extra test, was:

```
Tests run: 25, Failures: 0, Errors: 0, Skipped: 1
```

Report: `target/site/jacoco/index.html`.

## Coverage of `kz.iitu.spring_lab_01.catalog`

JaCoCo 0.8.16. Line percentage is covered lines / total lines. Branch percentage is the branch column in the report.

| | Lines | Branches |
| --- | --- | --- |
| Before the extra test | 78% (43 of 55) | 40% (4 of 10) |
| After `findAllReturnsEveryBookWhenTheAuthorFilterIsMissing` | 80% (44 of 55) | 60% (6 of 10) |

`BookService` itself, where the yellow line was:

| | Lines | Branches |
| --- | --- | --- |
| Before | 58% (14 of 24) | 40% (4 of 10) |
| After | 63% (15 of 24) | 60% (6 of 10) |

## Yellow line, then green

`BookService.findAll`, the author check. Only non-blank queries were executed, so two of the four branches were missed.

Before:

```
<span class="pc bpc" id="L19" title="2 of 4 branches missed.">
    if (author == null || author.isBlank()) {
```

The extra test calls `findAll(null)` and `findAll("   ")`. After the same `./mvnw verify`:

```
<span class="fc bfc" id="L19" title="All 4 branches covered.">
    if (author == null || author.isBlank()) {
```

## A branch that is still uncovered

`BookService.update` still has `if (repository.findById(id).isEmpty())` with both branches missed (line 40 in the report). That branch should be tested, not deleted: `PUT /api/books/{id}` answers 404 only when it returns `Optional.empty()`. Removing it would insert a book under an id the client only meant to replace.

## Docker was not available

Command:

```
docker info
```

Error:

```
docker : The term 'docker' is not recognized as the name of a cmdlet, function, script file, or operable program.
Check the spelling of the name, or if a path was included, verify that the path is correct and try again.
    + CategoryInfo          : ObjectNotFound: (docker:String) [], CommandNotFoundException
    + FullyQualifiedErrorId : CommandNotFoundException
```

`BookApiIntegrationTest` is written with `@Testcontainers`, a static `PostgreSQLContainer` (`postgres:17-alpine`) and `@ServiceConnection`. Surefire skipped it with: `disabledWithoutDocker is true and Docker is not available`. H2 is the database of the running application and of `@DataJpaTest`. It is not used in place of this test.

What the container test would prove that `@DataJpaTest` cannot: Flyway would apply V1–V6 to an empty PostgreSQL, then a real HTTP call would pass the security filter (HTTP Basic as `admin` / `user`), Bean Validation and the controller before JPA saved the row and a second call read it back. `@DataJpaTest` only runs the repository query on an embedded database and rolls the transaction back. It never starts PostgreSQL, never runs the web stack, and never checks that the migration and the entity mapping agree on that engine.
