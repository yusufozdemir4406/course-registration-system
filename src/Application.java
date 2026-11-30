/**
 * The application of one student to one course. An application keeps its score and
 * its creation time for its whole life, even when it moves between the enrolled
 * list and the waiting list of the course.
 */
public class Application {

    final Student student;
    final Course course;
    final int score;
    final long time;        // global creation order; smaller means earlier
    boolean enrolled;       // true: enrolled, false: on the waiting list
    int heapIndex;          // position inside the heap that currently holds it

    Application(Student student, Course course, int score, long time) {
        this.student = student;
        this.course = course;
        this.score = score;
        this.time = time;
    }

    /** Returns true if application a is stronger than application b. */
    static boolean stronger(Application a, Application b) {
        if (a.score != b.score) {
            return a.score > b.score;
        }
        return a.time < b.time;
    }
}
