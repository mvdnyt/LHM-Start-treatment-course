LHM Practice Management System - Assignment 2 (CP6UA19O Applied Software Engineering)
Student: Labeeb Nazar (33151098).  Use case UC-01 Start Treatment Course.
Requires JDK 11 or later (developed on JDK 21).

Folders
  src/lhm/model    domain classes (UML classes and the Bridge)
  src/lhm/ocl      OclConstraints and ConstraintViolationException
  src/lhm/service  LHMSystem (the 14 operations)
  src/lhm/app      StartTreatmentCourseUseCase, SeedData, Main
  test/lhm         JUnit 5 tests (mirrors the source packages)
  ocl/             LHM_Constraints.ocl (OCL 2.4 constraints)
  docs/            captured outputs (tests, Main, TDD red/green, mutation check, metrics)

Run the scenarios (Linux/macOS):  ./run_main.sh
Run all tests (Linux/macOS):      ./build_and_test.sh
  (set JUNIT_LIB to the folder holding the JUnit jars if they are not in /usr/share/java)

Windows / NetBeans (Ant project):
  1. Put the JUnit 5 jars on the Test Libraries path: junit-jupiter-api, -params, -engine,
     opentest4j, apiguardian-api and the junit-platform jars.
  2. Clean and Build, then from the project folder run the JUnit console launcher:
     java -jar junit-platform-console-standalone-1.10.1.jar --class-path "build\classes;build\test\classes" --scan-class-path --disable-banner
  Note: the NetBeans Ant "Test" action uses Ant's JUnit 4 runner and does not run JUnit 5 tests.
  Optional: pom.xml opens the project as a Maven project (not executed in the development environment).

Expected result: 130 tests successful, 0 failed.  Main prints 9 scenarios (docs/main_output.txt).
