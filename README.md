# Course Registration System

A university course registration engine written in **Java**. Students apply to courses, are enrolled, waitlisted or displaced by stronger applicants, and (in Phase 2) a **campus graph with Dijkstra's shortest-path algorithm** checks that a student can physically walk between back-to-back classes.

> Course project for CMPE 250 (Data Structures and Algorithms), Boğaziçi University. The only `java.util` class used is `ArrayList` – the hash tables, heaps, sorting and graph algorithms are all implemented in this repository.

## Features

- **Eligibility checks** on every application, in order: duplicate application, minimum GPA, time conflict and (Phase 2) reachability between buildings.
- **Seat allocation**: an eligible student takes a free seat, replaces a weaker enrolled student, or joins the waiting list; dropping a course gives the freed seat to the strongest waiting student.
- **Reports**: course occupancy ranked by fill ratio, and every student's schedule in chronological order.
- **Campus map**: undirected weighted graph in compressed adjacency arrays; Dijkstra with per-source distance caching and a point-to-point search with early exit.

## Data structures (all hand-written)

| File | Structure |
|------|-----------|
| `StrMap.java` | Hash map keyed by `String` (students, courses, graph nodes) |
| `AppHeap.java` | Indexed binary heap of applications – O(log n) removal of any element; used for both the waiting list (strongest on top) and the enrolled list (weakest on top) |
| `CampusGraph.java` | Weighted graph + Dijkstra with caching |
| `Sorter.java` | Sorting routines for the reports |
| `Student.java`, `Course.java`, `Application.java` | Domain classes |
| `Main.java` | Command parser and dispatcher |

GPAs are parsed into integer hundredths and times into minutes since midnight, so no floating-point comparisons are needed.

## Commands

```
AddStudent <ID> <Name> <Surname> <Department> <Year> <GPA>
AddCourse <Code> <Capacity> <MinGPA> <Day> <Start> <End> <Building>
Apply <StudentID> <CourseCode>
Drop <StudentID> <CourseCode>
GetRegistrationStatus <StudentID> <CourseCode>
GetStudent <StudentID>
GetCourse <CourseCode>
CourseOccupancy
StudentRegistration
Route <NodeA> <NodeB>            # Phase 2
```

## Build & run

```bash
javac -d out src/*.java

# Phase 1 – registration only
java -cp out Main 1 <input_file> <output_file>

# Phase 2 – registration + campus graph
java -cp out Main 2 <graph_file> <input_file> <output_file>
```

Each line of `<graph_file>` is `<NodeA> <NodeB> <Minutes>`.
