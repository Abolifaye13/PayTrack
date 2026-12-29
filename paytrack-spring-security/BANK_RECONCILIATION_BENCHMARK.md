# PayTrack Bank Reconciliation Performance Benchmark

## Environment
- Java: OpenJDK 21 LTS
- Framework: Java / JUnit 5
- Dataset: Synthetic CSV dataset

## Dataset
- Statement lines: 500
- Payment candidates: 450
- Automatic matches: 400
- Matching rate: 80%
- False matches: 0

## Benchmark Configuration
- Warmup iterations: 20
- Measured iterations: 100

## Performance Results
- Total measured time: 0.4079635 seconds
- Average batch time: 4.079635 ms
- Throughput: 122559.98 statement lines/second

## Validation
- Benchmark test: PASSED
- Functional test suite: 117/117 PASSED
- False matches: 0

## Note
Results represent a local synthetic benchmark and should not
be interpreted as production performance guarantees.
