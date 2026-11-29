# JMEOS generation

JMEOS is the Java binding of MEOS, a projection of the MEOS-API catalog `meos-idl.json`, as every
MobilityDB binding is: the catalog is the one place a MEOS header is parsed. The rule every binding
follows is stated in MobilityDB's
[generation plan](https://github.com/MobilityDB/MobilityDB/blob/master/doc/contributing/generation/BINDINGS.md);
this document states how JMEOS and the JVM engines built on it follow each part of it.

## The catalog

`tools/regen-from-catalog.sh` stages the catalog at `codegen/input/meos-idl.json` and libmeos at
`jmeos-core/src/libmeos.so`, both derived from one MobilityDB commit by MEOS-API's `provision-meos`
action, CI's from MobilityDB master. Neither is committed.

## What is generated

- **The FFI**, `codegen/src/main/java/FunctionsGenerator.java`: `functions.GeneratedFunctions`, a
  JNR binding of every catalog function by its symbol, written into `target/generated-sources/` at
  `generate-sources`.
- **The object layer**, two generators of the `codegen` module, run by `jmeos-core/pom.xml`:
  `ObjectLayerGenerator.java` writes the interfaces of `default` methods a class of the hand type layer
  implements, each method one of the class's `objectModel` methods under its `ooName`;
  `ObjectClassGenerator.java` writes a class for every class of the object model the hand layer has
  none for, with the readers and writers of its type and its `toString`.
- **The surfaces of the JVM engines**, `tools/codegen_jvm.py`, which each engine stages from this
  repository and runs at its own `generate-sources`: the `MeosOps*` facades of MobilityFlink and
  MobilityKafka (`--engine flink`, `--engine kafka`) and the typed SQL surfaces of MobilityFlink and
  MobilitySpark (`--engine flink-sql`, `--engine spark-sql`), calling `GeneratedFunctions`.
  `tools/sql-surface-gaps.txt` lists the public SQL functions the SQL surfaces do not reach and
  `tools/facade-portable-gaps.txt` the portable names the facades do not carry, each with its reason;
  a name missing from a ledger fails the generation. An entry the facades carry again fails it too;
  an entry the SQL surfaces reach again is reported, to be removed with `--rebaseline`.
  `tools/check_owned_names.py` refuses a SQL name Spark or Flink owns.

## The rule

1. **Every catalog function of an enabled family is bound.** `GeneratedFunctions` binds every catalog
   function of an enabled family, through JNR by its symbol, with no list of headers.
2. **Two layers.** `GeneratedFunctions` is the low-level layer and binds the internal functions too;
   the object layer and the engines' surfaces leave out the `meos_internal` group.
3. **A function is declared from its catalog signature.** JNR declares each function from its catalog
   signature; no header is read or included.
4. **The catalog of the MEOS the binding builds against.** The catalog and libmeos come from one
   MobilityDB commit, and `jmeos-core`'s suite runs against that libmeos.
5. **The object layer from the object model.** In part: the 65 classes under
   `jmeos-core/src/main/java/types/` are written by hand, beside the generated interfaces and classes;
   generating them, so that `tgeometry`, the extended families, the cells and `tbigint` have theirs, is
   item B25 of the generation plan.

## Regenerating by hand

```console
CATALOG=<meos-idl.json> LIBMEOS=<libmeos.so> tools/regen-from-catalog.sh
```

It stages the catalog and libmeos, builds `jar/JMEOS.jar` and runs the suite. A JVM engine refreshes
against MobilityDB master with its own `tools/refresh-from-master.sh`, which builds this jar and stages
`tools/codegen_jvm.py` and its ledgers through MEOS-API's `refresh-binding.sh`.
