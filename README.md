# Course Enrollment Testing Lab — CA4

Software Testing · 810102501 and 810102423

Test coverage and mutation testing of a three-class course-enrollment module. We used EP, BVA and FSM-based black-box tests, Edge-Pair and CACC white-box tests, and PITest mutation analysis with the RIPR model. The analysis is in [`report.pdf`](report.pdf). The production code in `src/main/java` is the unchanged starter code.

## Structure

```text
.
├── pom.xml                      # starter configuration (JUnit 5, JaCoCo 0.8.12, PITest 1.20.4 STRONGER)
├── report.pdf                   # the report
├── src/main/java/...            # unchanged code under test
├── src/test/java/edu/university/enrollment/
│   ├── baseline_ai/             # stage-zero AI tests, kept exactly as generated
│   ├── blackbox/                # EP, BVA, FSM transitions and transition pairs
│   ├── whitebox/                # Edge-Pair test paths and CACC pairs
│   └── mutation/                # targeted tests for surviving baseline mutants
├── reports/
│   ├── baseline/{jacoco,pit}/   # HTML reports with only baseline_ai present
│   └── final/{jacoco,pit}/      # HTML reports for the complete suite
└── docs/
    ├── ai-baseline/             # prompt and verbatim AI answer (tests, EP/BVA table, FSM)
    ├── experiments/             # evidence used in the report (trace patch, branch-adequate test set)
    ├── figures/                 # PIT screenshot and photos of the hand-drawn FSM and CFG
    └── report/                  # report source (HTML/CSS) and the PDF build script
```

## Requirements

- JDK 17 or newer
- Maven 3.9 or newer
- Node.js with Playwright and Chromium, only to rebuild `report.pdf`

## Run

Run the tests:

```bash
mvn clean test
```

Generate the JaCoCo report (`target/site/jacoco/index.html`):

```bash
mvn clean test jacoco:report
```

Run the mutation analysis (`target/pit-reports/index.html`):

```bash
mvn test org.pitest:pitest-maven:mutationCoverage -DtimestampedReports=false
```

`reports/final` is a copy of these two outputs for the complete suite. `reports/baseline` was produced with the same commands while `baseline_ai` was the only test package.

## Results

| Metric | baseline_ai | final |
|---|---|---|
| Test methods / executions | 67 / 167 | 148 / 350 |
| JaCoCo line coverage | 132/133 (99.2%) | 132/133 (99.2%) |
| JaCoCo branch coverage | 100/102 (98.0%) | 100/102 (98.0%) |
| PIT mutation coverage | 168/172 (97.7%) | 169/172 (98.3%) |
| PIT test strength | 168/172 (97.7%) | 169/172 (98.3%) |

The three surviving mutants are equivalent. The uncovered line and branches are unreachable. The report gives a proof for each.

## Rebuild the report

`report.pdf` is built from `docs/report/report.html`. The hand-drawn diagrams are `docs/figures/fsm-hand-drawn.jpg` and `docs/figures/cfg-hand-drawn.jpg`. Rebuild with:

```bash
node docs/report/build-pdf.js
```
