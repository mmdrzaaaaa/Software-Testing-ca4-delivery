# Supporting experiments

These files support statements in `report.pdf`. They are not part of the Maven test suites, and none of them changes `src/main/java`.

## `trace-instrumentation.patch`

A temporary copy of `CourseEnrollment.java` that records the CFG node sequence of every `validateParticipant` call (node numbers as in the report) and the clause values `a b c d = P` of every loyalty-predicate evaluation. It was applied only in a scratch copy of the project. It showed that `baseline_ai` executes all 11 Edge-Pair test paths and all CACC rows, and that `whitebox` executes exactly the 11 designed paths and the 5 CACC rows.

To repeat it, copy the project to a scratch folder, keep only the test package you want to trace, and run:

```bash
patch -p0 < docs/experiments/trace-instrumentation.patch
```

```bash
mvn -q test
```

The trace is written to `trace.txt` in that folder.

## `BranchAdequateTest.java`

A test set that reaches 100% JaCoCo branch coverage on lines 79–100 of `CourseEnrollment` and on `ScholarshipParticipant`, yet misses Edge-Pair [10,12,13] and the CACC pair for clause `a`. Run it in a scratch copy with only this test, in package `edu.university.enrollment.exp`, using `mvn clean test jacoco:report`.
