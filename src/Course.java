/**
 * A course with a single weekly session. The enrolled applications are kept in a heap
 * with the weakest on top (the one that may lose its seat), and the waiting
 * applications in a heap with the strongest on top (the next one to be promoted).
 */
public class Course {

    final String code;
    final String department;
    final int capacity;
    final int minGpa;           // multiplied by 100
    final int day;              // 0 = Mon ... 4 = Fri
    final int start;            // minutes since midnight
    final int end;
    final String dayText;
    final String startText;
    final String endText;
    final String building;
    int buildingNode = -1;      // node id in the campus graph (Phase 2)

    final AppHeap enrolled = new AppHeap(false);
    final AppHeap waiting = new AppHeap(true);

    Course(String code, int capacity, int minGpa, int day, int start, int end,
           String dayText, String startText, String endText, String building) {
        this.code = code;
        this.department = leadingLetters(code);
        this.capacity = capacity;
        this.minGpa = minGpa;
        this.day = day;
        this.start = start;
        this.end = end;
        this.dayText = dayText;
        this.startText = startText;
        this.endText = endText;
        this.building = building;
    }

    /** The department of a course is the leading letters of its code (CMPE205 -> CMPE). */
    private static String leadingLetters(String code) {
        int i = 0;
        while (i < code.length() && Character.isLetter(code.charAt(i))) {
            i++;
        }
        return code.substring(0, i);
    }
}
