# JMEOS generation

JMEOS is a projection of the MEOS-API catalog (`meos-idl.json`), derived from MobilityDB master.
This document states the rule every MobilityDB binding follows, as MobilityDB's
[`doc/contributing/generation/BINDINGS.md`](https://github.com/MobilityDB/MobilityDB/blob/master/doc/contributing/generation/BINDINGS.md)
writes it, and how JMEOS and the JVM engines built on it meet each part of it.

## The generators

- `codegen/src/main/java/FunctionsGenerator.java` writes the flat layer, `functions.GeneratedFunctions`:
  a JNR binding of every catalog function by its symbol, written into `target/generated-sources/` at
  `generate-sources`. Beside it, it writes `functions.MeosConvert`, the conversions between the MEOS
  time values and geometries and their Java types (`OffsetDateTime`, `LocalDateTime`, `LocalDate`,
  `LocalTime`, `OffsetTime`, `Duration` and the JTS `Geometry`), each through the MEOS function that
  states the value's parts, as MEOS.NET writes `MEOSConvert.g.cs`; a function the catalog does not
  bind stops the generation. It also writes `functions.JmeosVersion`, the version pair of JMEOS
  under its own name, `jmeos_version` and `jmeos_full_version`, each name derived from the
  binding's name, `JMEOS`, and the version read from the project version the build writes into
  `jmeos/version.properties`, as MobilityDuck writes `mobilityduckVersion`.
- `codegen/src/main/java/ObjectClassGenerator.java`, run by `jmeos-core/pom.xml`, writes the object
  layer, the package `types`: a class for every class of the object model with the readers and
  writers of its type, its `toString`, and its `objectModel` methods, operators and aggregates under
  their `ooName`, and `types.MeosFactory`, which answers a pointer of a temporal value, a set, a span
  or a span set as the class of the type its header carries, and a pointer of a `GSERIALIZED` as a
  `Geometry` or a `Geography` by the geodetic flag of its header (`LWFLAG_GEODETIC` in `gflags`).
- `tools/codegen_jvm.py` writes the surfaces of the JVM engines, which each engine stages from this
  repository and runs at its own `generate-sources`: the `MeosOps*` facades of MobilityFlink and
  MobilityKafka (`--engine flink`, `--engine kafka`) and the typed SQL surfaces of MobilityFlink and
  MobilitySpark (`--engine flink-sql`, `--engine spark-sql`), calling `GeneratedFunctions`.
  `tools/sql-surface-gaps.txt` lists the public SQL functions the SQL surfaces do not reach and
  `tools/facade-portable-gaps.txt` the portable names the facades do not carry, each with its reason;
  a name missing from a ledger fails the generation. An entry the facades carry again fails it too;
  an entry the SQL surfaces reach again is reported, to be removed with `--rebaseline`.
  `tools/check_owned_names.py` refuses a SQL name Spark or Flink owns.
- `tools/regen-from-catalog.sh` stages the catalog at `codegen/input/meos-idl.json` and libmeos at
  `jmeos-core/src/libmeos.so`, both derived from one MobilityDB commit by MEOS-API's `provision-meos`
  action, CI's from MobilityDB master, neither of them committed; it builds `jar/JMEOS.jar` and runs
  the suite against that libmeos:

  ```console
  CATALOG=<meos-idl.json> LIBMEOS=<libmeos.so> tools/regen-from-catalog.sh
  ```

  A JVM engine refreshes against MobilityDB master with its own `tools/refresh-from-master.sh`, which
  builds this jar and stages `tools/codegen_jvm.py` and its ledgers through MEOS-API's
  `refresh-binding.sh`.

## The rule, part by part

1. **A binding binds every catalog function of an enabled family.** `GeneratedFunctions` binds every
   catalog function of an enabled family, through JNR by its symbol, with no list of headers.
2. **A binding has two layers.** `GeneratedFunctions` is the low-level layer and binds the internal
   functions too; the object layer and the engines' surfaces leave out the `meos_internal` group.
3. **A function is declared from its catalog signature.** JNR declares each function from its catalog
   signature; no header is read or included.
4. **A binding generates from the catalog of the MEOS it builds against.** The catalog and libmeos
   come from one MobilityDB commit, and `jmeos-core`'s suite runs against that libmeos.
5. **A binding's object layer is generated from the catalog's object model.** `ObjectClassGenerator`
   writes every file of the package `types` at `generate-sources`, 226 over the catalog of MobilityDB
   `61d4638b1b`: every class, method, name and default string comes from `objectModel`, and no
   hand-written class stands beside them. A member takes each operand as the class of its C type;
   members the classes of their C types give one Java signature take instead the classes their SQL
   signatures state (`sqlSignatures`), so each MEOS function is an overload the compiler tells apart
   (`tIntersects(TCBuffer)` and `tIntersects(TRGeometry)` of `Geometry`). A member whose SQL
   signatures state the columns of their rows (`sqlSignatures[].columns`) answers a list of records,
   one a row, or the record of its one row when the signature is not `retSet`: the record is a Java
   `record` named as the row's SQL type (`int_tstzspanset` is `IntTsTzSpanSet`), else as the SQL
   function when that type is `record` (`jsonbEach` is `JsonbEach`), and its fields are the columns,
   in their order, each of the class of its SQL type. A member whose signatures over a class name
   several records (`timeSplit` of `Temporal`) is a member of each class below it instead, answering
   the record its own signatures name (`List<TimeTInt>` of `TInt`).
   A member of a function writing several values answers the record the catalog states for it
   (`objectModel.records`): the `next` of an index cursor an `IndexNeighbor`, `null` at the end of
   the walk, and `minimumBoundingRadius` of `Geometry` a `BoundingCircle`. A field read from an
   array the function answers or fills beside it is a list, empty for an array MEOS leaves NULL.
   An element the catalog flags absent (`arrayShape.nulls`, a nodata pixel of `dumpValues`) is
   `null` in the list a member answers, as the arrays a member takes write one.
   A null element of a list raises "null array element not allowed in this context", as in
   MobilityDB, but in a list of texts whose NULL elements MEOS reads (`nullableElements`): the null
   values of `Jsonb.makeTwoArg(keys, values)` are the JSON null.

## What is written by hand

`jmeos-core/src/main/java/functions/`: the MEOS error handler `MeosErrorHandler.java`;
`jmeos-core/src/main/java/utils/JarLibraryLoader.java`.
