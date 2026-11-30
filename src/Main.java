import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;

/**
 * CMPE250 Project 2 - Course Registration System
 *
 * Usage:
 *   Phase 1: java -cp src Main 1 <input_file> <output_file>
 *   Phase 2: java -cp src Main 2 <graph_file> <input_file> <output_file>
 *
 * Only java.util.ArrayList is used from java.util; every other data structure
 * (hash table, heaps, sorting, Dijkstra) is implemented in this project.
 */
public class Main {

    private static final String[] DAY_NAMES = {"Mon", "Tue", "Wed", "Thu", "Fri"};

    private static int phase;
    private static CampusGraph graph;

    private static final StrMap<Student> students = new StrMap<>(1 << 16);
    private static final StrMap<Course> courses = new StrMap<>(1 << 12);
    private static final ArrayList<Student> studentList = new ArrayList<>();
    private static final ArrayList<Course> courseList = new ArrayList<>();

    /** Students sorted by ID; rebuilt only when new students were added since the last sort. */
    private static Student[] sortedStudents = new Student[0];

    /** Creation counter of applications, used to break score ties. */
    private static long applicationClock = 0;

    public static void main(String[] args) throws IOException {
        if (args.length < 3) {
            System.err.println("Usage: java Main 1 <input> <output>  |  java Main 2 <graph> <input> <output>");
            return;
        }

        phase = Integer.parseInt(args[0]);
        String inputFile;
        String outputFile;

        if (phase == 2) {
            inputFile = args[2];
            outputFile = args[3];
            readGraph(args[1]);
        } else {
            inputFile = args[1];
            outputFile = args[2];
        }

        BufferedReader reader = new BufferedReader(new FileReader(inputFile), 1 << 16);
        BufferedWriter writer = new BufferedWriter(new FileWriter(outputFile), 1 << 16);
        StringBuilder out = new StringBuilder(1 << 17);

        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] p = line.split("\\s+");

            String result;
            try {
                result = execute(p);
            } catch (RuntimeException e) {
                // Missing arguments or malformed numbers: treat as an invalid command.
                result = "ERROR";
            }

            out.append(result).append('\n');
            if (out.length() > (1 << 16)) {
                writer.write(out.toString());
                out.setLength(0);
            }
        }
        writer.write(out.toString());

        reader.close();
        writer.close();
    }

    /** Dispatches one command and returns its output text. */
    private static String execute(String[] p) {
        switch (p[0]) {
            case "AddStudent":            // AddStudent <ID> <Name> <Surname> <Department> <Year> <GPA>
                requireArgs(p, 7);
                return addStudent(p[1], p[2], p[3], p[4], p[5], p[6]);
            case "AddCourse":             // AddCourse <Code> <Capacity> <MinGPA> <Day> <Start> <End> <Building>
                requireArgs(p, 8);
                return addCourse(p[1], p[2], p[3], p[4], p[5], p[6], p[7]);
            case "Apply":                 // Apply <StudentID> <CourseCode>
                requireArgs(p, 3);
                return apply(p[1], p[2]);
            case "Drop":                  // Drop <StudentID> <CourseCode>
                requireArgs(p, 3);
                return drop(p[1], p[2]);
            case "GetRegistrationStatus": // GetRegistrationStatus <StudentID> <CourseCode>
                requireArgs(p, 3);
                return getRegistrationStatus(p[1], p[2]);
            case "GetStudent":            // GetStudent <StudentID>
                requireArgs(p, 2);
                return getStudent(p[1]);
            case "GetCourse":             // GetCourse <CourseCode>
                requireArgs(p, 2);
                return getCourse(p[1]);
            case "CourseOccupancy":       // CourseOccupancy
                requireArgs(p, 1);
                return courseOccupancy();
            case "StudentRegistration":   // StudentRegistration
                requireArgs(p, 1);
                return studentRegistration();
            case "Route":                 // Route <NodeA> <NodeB>
                if (phase != 2) {
                    return "ERROR";
                }
                requireArgs(p, 3);
                return route(p[1], p[2]);
            default:
                return "ERROR";
        }
    }

    private static void requireArgs(String[] p, int count) {
        if (p.length != count) {
            throw new IllegalArgumentException("wrong number of arguments");
        }
    }

    // ------------------------------------------------------------------ parsing helpers

    /** Parses a decimal such as "3.50" into hundredths (350) without floating point. */
    private static int parseHundredths(String text) {
        int dot = text.indexOf('.');
        if (dot < 0) {
            return Integer.parseInt(text) * 100;
        }
        String whole = text.substring(0, dot);
        String fraction = text.substring(dot + 1);
        if (fraction.length() > 2 || fraction.isEmpty()) {
            throw new NumberFormatException(text);
        }
        if (fraction.length() == 1) {
            fraction = fraction + "0";
        }
        int wholeValue = whole.isEmpty() ? 0 : Integer.parseInt(whole);
        return wholeValue * 100 + Integer.parseInt(fraction);
    }

    /** Parses "HH:MM" into minutes since midnight. */
    private static int parseTime(String text) {
        int colon = text.indexOf(':');
        if (colon < 0) {
            throw new NumberFormatException(text);
        }
        return Integer.parseInt(text.substring(0, colon)) * 60 + Integer.parseInt(text.substring(colon + 1));
    }

    /** Converts Mon..Fri to 0..4. */
    private static int parseDay(String text) {
        for (int d = 0; d < 5; d++) {
            if (DAY_NAMES[d].equals(text)) {
                return d;
            }
        }
        throw new IllegalArgumentException("unknown day " + text);
    }

    // ------------------------------------------------------------------ Phase 2 input

    /** Reads the campus map. Every line of the file is "<NodeA> <NodeB> <Minutes>". */
    static void readGraph(String graphFile) throws IOException {
        graph = new CampusGraph();
        BufferedReader reader = new BufferedReader(new FileReader(graphFile), 1 << 16);
        String line;
        while ((line = reader.readLine()) != null) {
            line = line.trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] p = line.split("\\s+");
            if (p.length < 3) {
                continue;
            }
            graph.addEdge(p[0], p[1], Integer.parseInt(p[2]));
        }
        reader.close();
        graph.build();
    }

    /** True if a student can walk from one course building to another within the given minutes. */
    private static boolean canWalk(Course from, Course to, int minutes) {
        if (from.building.equals(to.building)) {
            return minutes >= 0;
        }
        return graph.withinLimit(from.buildingNode, to.buildingNode, minutes);
    }

    // ------------------------------------------------------------------ setup commands

    static String addStudent(String id, String name, String surname, String department, String year, String gpa) {
        if (students.get(id) != null) {
            return "Student " + id + " already exists.";
        }
        Student s = new Student(id, name, surname, department, Integer.parseInt(year), parseHundredths(gpa));
        students.put(id, s);
        studentList.add(s);
        return "Student " + name + " " + surname + " (" + id + ") added.";
    }

    static String addCourse(String code, String capacity, String minGpa, String day, String start, String end,
                            String building) {
        if (courses.get(code) != null) {
            return "Course " + code + " already exists.";
        }
        Course c = new Course(code, Integer.parseInt(capacity), parseHundredths(minGpa), parseDay(day),
                parseTime(start), parseTime(end), day, start, end, building);
        if (phase == 2) {
            c.buildingNode = graph.find(building);
        }
        courses.put(code, c);
        courseList.add(c);
        return "Course " + code + " added.";
    }

    // ------------------------------------------------------------------ registration commands

    /**
     * Student applies to a course. The checks of the description are made in order:
     * already applied, GPA, time conflict, reachability (Phase 2). An eligible student
     * takes a free seat, takes the seat of a weaker enrolled student, or waits.
     */
    static String apply(String studentId, String courseCode) {
        Student s = students.get(studentId);
        Course c = courses.get(courseCode);
        if (s == null || c == null) {
            return "ERROR";
        }
        String prefix = studentId + " rejected from " + courseCode + ": ";

        // 1. Already applied.
        if (s.findApplication(c) != null) {
            return prefix + "already applied.";
        }
        // 2. GPA.
        if (s.gpa < c.minGpa) {
            return prefix + "insufficient GPA.";
        }
        // 3. Time conflict with the sessions immediately before and after C on that day.
        Course before = null;
        Course after = null;
        ArrayList<Application> list = s.day(c.day);
        if (list != null && !list.isEmpty()) {
            int i = Student.upperBound(list, c.start);
            if (i > 0) {
                before = list.get(i - 1).course;
            }
            if (i < list.size()) {
                after = list.get(i).course;
            }
        }
        if (before != null && before.end > c.start) {
            return prefix + "time conflict with " + before.code + ".";
        }
        if (after != null && c.end > after.start) {
            return prefix + "time conflict with " + after.code + ".";
        }
        // 4. Reachability (Phase 2 only).
        if (phase == 2) {
            if (before != null && !canWalk(before, c, c.start - before.end)) {
                return prefix + "cannot reach on time.";
            }
            if (after != null && !canWalk(c, after, after.start - c.end)) {
                return prefix + "cannot reach on time.";
            }
        }

        // Eligible: create the application.
        int sameDepartment = s.department.equals(c.department) ? 1 : 0;
        int score = 325 * sameDepartment + 125 * s.year + s.gpa;
        Application app = new Application(s, c, score, applicationClock++);
        s.addToSchedule(app);

        if (c.enrolled.size() < c.capacity) {
            app.enrolled = true;
            c.enrolled.add(app);
            return studentId + " enrolled in " + courseCode + ".";
        }
        Application weakest = c.enrolled.peek();
        if (weakest != null && Application.stronger(app, weakest)) {
            c.enrolled.poll();
            weakest.enrolled = false;
            c.waiting.add(weakest);
            app.enrolled = true;
            c.enrolled.add(app);
            return studentId + " enrolled in " + courseCode + ", " + weakest.student.id + " moved to waiting list.";
        }
        app.enrolled = false;
        c.waiting.add(app);
        return studentId + " added to waiting list of " + courseCode + ".";
    }

    /** Removes the application of a student; a freed seat goes to the strongest waiting student. */
    static String drop(String studentId, String courseCode) {
        Student s = students.get(studentId);
        Course c = courses.get(courseCode);
        if (s == null || c == null) {
            return "ERROR";
        }
        Application app = s.findApplication(c);
        if (app == null) {
            return studentId + " is not registered or waiting for " + courseCode + ".";
        }
        s.removeFromSchedule(app);
        if (!app.enrolled) {
            c.waiting.remove(app);
            return studentId + " removed from waiting list of " + courseCode + ".";
        }
        c.enrolled.remove(app);
        Application promoted = c.waiting.poll();
        if (promoted == null) {
            return studentId + " dropped " + courseCode + ".";
        }
        promoted.enrolled = true;
        c.enrolled.add(promoted);
        return studentId + " dropped " + courseCode + ", " + promoted.student.id + " promoted from waiting list.";
    }

    // ------------------------------------------------------------------ query commands

    static String getRegistrationStatus(String studentId, String courseCode) {
        Student s = students.get(studentId);
        Course c = courses.get(courseCode);
        if (s == null || c == null) {
            return "ERROR";
        }
        Application app = s.findApplication(c);
        if (app == null) {
            return studentId + " has no application for " + courseCode + ".";
        }
        if (app.enrolled) {
            return studentId + " is enrolled in " + courseCode + ".";
        }
        return studentId + " is on the waiting list of " + courseCode + ".";
    }

    static String getStudent(String studentId) {
        Student s = students.get(studentId);
        if (s == null) {
            return "ERROR";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Schedule of ").append(s.id).append(" (").append(s.name).append(' ').append(s.surname).append(')');
        if (s.scheduleEmpty()) {
            return sb.append(": empty.").toString();
        }
        sb.append(':');
        for (int d = 0; d < 5; d++) {
            ArrayList<Application> list = s.day(d);
            if (list == null) {
                continue;
            }
            for (int i = 0; i < list.size(); i++) {
                Application app = list.get(i);
                Course c = app.course;
                sb.append("\n- ").append(c.code).append(" (").append(c.dayText).append(' ')
                        .append(c.startText).append('-').append(c.endText).append(", ")
                        .append(c.building).append("): ").append(app.enrolled ? "ENROLLED" : "WAITING");
            }
        }
        return sb.toString();
    }

    static String getCourse(String courseCode) {
        Course c = courses.get(courseCode);
        if (c == null) {
            return "ERROR";
        }
        StringBuilder sb = new StringBuilder();
        sb.append("Roster for ").append(c.code).append(" (").append(c.enrolled.size()).append('/')
                .append(c.capacity).append("):\nEnrolled: ");
        appendRoster(sb, c.enrolled.sortedStrongestFirst());
        sb.append("\nWaiting: ");
        appendRoster(sb, c.waiting.sortedStrongestFirst());
        return sb.toString();
    }

    private static void appendRoster(StringBuilder sb, Application[] apps) {
        if (apps.length == 0) {
            sb.append("none");
            return;
        }
        for (int i = 0; i < apps.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(apps[i].student.id).append(" (").append(apps[i].score).append(')');
        }
    }

    static String route(String nodeA, String nodeB) {
        int a = graph.find(nodeA);
        int b = graph.find(nodeB);
        int d = graph.distance(a, b);
        if (d == CampusGraph.INF) {
            return "Cannot reach " + nodeB + " from " + nodeA + ".";
        }
        return "Shortest walk from " + nodeA + " to " + nodeB + " is " + d + " minutes.";
    }

    // ------------------------------------------------------------------ report commands

    /** Courses by fill ratio (descending, compared exactly with long products), then by code. */
    static String courseOccupancy() {
        Course[] sorted = courseList.toArray(new Course[0]);
        Sorter.sort(sorted, (x, y) -> {
            long left = (long) x.enrolled.size() * y.capacity;
            long right = (long) y.enrolled.size() * x.capacity;
            if (left != right) {
                return left > right ? -1 : 1;
            }
            return x.code.compareTo(y.code);
        });
        StringBuilder sb = new StringBuilder("Course occupancy:");
        for (Course c : sorted) {
            sb.append("\n- ").append(c.code).append(": ").append(c.enrolled.size()).append('/')
                    .append(c.capacity).append(" (waiting: ").append(c.waiting.size()).append(')');
        }
        return sb.toString();
    }

    /** All students by ID with their active schedules in chronological order. */
    static String studentRegistration() {
        if (sortedStudents.length != studentList.size()) {
            sortedStudents = studentList.toArray(new Student[0]);
            Sorter.sort(sortedStudents, (x, y) -> x.id.compareTo(y.id));
        }
        StringBuilder sb = new StringBuilder("Student registrations:");
        for (Student s : sortedStudents) {
            sb.append("\n- ").append(s.id).append(": ");
            boolean first = true;
            for (int d = 0; d < 5; d++) {
                ArrayList<Application> list = s.day(d);
                if (list == null) {
                    continue;
                }
                for (int i = 0; i < list.size(); i++) {
                    Application app = list.get(i);
                    if (!first) {
                        sb.append(", ");
                    }
                    first = false;
                    sb.append(app.course.code).append(app.enrolled ? " (ENROLLED)" : " (WAITING)");
                }
            }
            if (first) {
                sb.append("none");
            }
        }
        return sb.toString();
    }
}
