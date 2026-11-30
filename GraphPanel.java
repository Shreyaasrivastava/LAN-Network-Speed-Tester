import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;

// Draws a simple bar graph of the last few test speeds.
// Upload bars are blue, download bars are green.
public class GraphPanel extends JPanel {

    private ArrayList<TestResult> data = new ArrayList<TestResult>();

    public GraphPanel() {
        setPreferredSize(new Dimension(400, 200));
        setBackground(Color.WHITE);
    }

    public void setData(ArrayList<TestResult> results) {
        data = results;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        int left = 50, bottom = 30, top = 20;

        g.setColor(Color.BLACK);
        g.drawLine(left, top, left, h - bottom);
        g.drawLine(left, h - bottom, w - 10, h - bottom);
        g.drawString("Mbps", 5, 15);

        if (data.isEmpty()) {
            g.drawString("No tests yet", w / 2 - 30, h / 2);
            return;
        }

        // only show the last 10 tests
        int start = Math.max(0, data.size() - 10);
        int count = data.size() - start;

        double max = 1;
        for (int i = start; i < data.size(); i++) {
            if (data.get(i).mbps > max) max = data.get(i).mbps;
        }

        int graphHeight = h - bottom - top - 5;
        int slot = (w - left - 20) / count;
        int barWidth = Math.max(5, slot - 10);

        for (int i = 0; i < count; i++) {
            TestResult r = data.get(start + i);
            int barHeight = (int) (r.mbps / max * graphHeight);
            int x = left + 10 + i * slot;
            int y = h - bottom - barHeight;

            if (r.type.equals("Upload")) g.setColor(new Color(50, 100, 200));
            else g.setColor(new Color(40, 160, 80));

            g.fillRect(x, y, barWidth, barHeight);
            g.setColor(Color.BLACK);
            g.drawString(String.format("%.0f", r.mbps), x, y - 3);
            g.drawString("" + (start + i + 1), x + barWidth / 3, h - bottom + 15);
        }
    }
}