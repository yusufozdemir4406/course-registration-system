import java.util.ArrayList;

/**
 * A student and its active schedule. The schedule is kept as one list per weekday,
 * sorted by start time. Sessions in the active schedule never overlap, so start
 * times inside one day are unique and binary search can be used.
 */
public class Student {

    final String id;
    final String name;
    final String surname;
    final String department;
    final int year;
    final int gpa;          // GPA multiplied by 100

    /** days.get(d) holds the applications of weekday d (0 = Mon); created on demand. */
    private ArrayList<ArrayList<Application>> days;

    Student(String id, String name, String surname, String department, int year, int gpa) {
        this.id = id;
        this.name = name;
        this.surname = surname;
        this.department = department;
        this.year = year;
        this.gpa = gpa;
    }

    /** Returns the sessions of the given day, or null if the student has none yet. */
    ArrayList<Application> day(int d) {
        return days == null ? null : days.get(d);
    }

    /** Index of the first session of the list whose start time is greater than start. */
    static int upperBound(ArrayList<Application> list, int start) {
        int lo = 0;
        int hi = list.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (list.get(mid).course.start <= start) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** Returns this student's application to the course, or null if there is none. */
    Application findApplication(Course course) {
        ArrayList<Application> list = day(course.day);
        if (list == null) {
            return null;
        }
        int i = upperBound(list, course.start) - 1;
        if (i >= 0) {
            Application app = list.get(i);
            if (app.course == course) {
                return app;
            }
        }
        return null;
    }

    /** Adds an application to the schedule, keeping the day sorted by start time. */
    void addToSchedule(Application app) {
        if (days == null) {
            days = new ArrayList<>(5);
            for (int d = 0; d < 5; d++) {
                days.add(null);
            }
        }
        int d = app.course.day;
        if (days.get(d) == null) {
            days.set(d, new ArrayList<>(2));
        }
        ArrayList<Application> list = days.get(d);
        list.add(upperBound(list, app.course.start), app);
    }

    /** Removes an application from the schedule. */
    void removeFromSchedule(Application app) {
        ArrayList<Application> list = days.get(app.course.day);
        int i = upperBound(list, app.course.start) - 1;
        list.remove(i);
    }

    /** True if the active schedule contains no course. */
    boolean scheduleEmpty() {
        if (days == null) {
            return true;
        }
        for (int d = 0; d < 5; d++) {
            if (days.get(d) != null && !days.get(d).isEmpty()) {
                return false;
            }
        }
        return true;
    }
}
