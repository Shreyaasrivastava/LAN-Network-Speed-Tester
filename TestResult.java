// Stores the result of one speed test.
public class TestResult {

    String type;      // "Upload" or "Download"
    int sizeMB;
    double seconds;
    double mbps;
    String time;      // when the test was done

    public TestResult(String type, int sizeMB, double seconds, double mbps, String time) {
        this.type = type;
        this.sizeMB = sizeMB;
        this.seconds = seconds;
        this.mbps = mbps;
        this.time = time;
    }

    // line format used in history.csv
    public String toCsv() {
        return time + "," + type + "," + sizeMB + "," + seconds + "," + mbps;
    }

    public static TestResult fromCsv(String line) {
        String[] p = line.split(",");
        return new TestResult(p[1], Integer.parseInt(p[2]),
                Double.parseDouble(p[3]), Double.parseDouble(p[4]), p[0]);
    }
}