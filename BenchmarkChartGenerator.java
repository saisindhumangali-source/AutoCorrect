import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Generates publication-ready PNG line charts from benchmark_results/results.csv
 * using only the standard JDK (zero external charting libraries).
 */
public class BenchmarkChartGenerator {

    private static final Color BG = Color.WHITE;
    private static final Color GRID = new Color(226, 232, 240);
    private static final Color AXIS = new Color(71, 85, 105);
    private static final Color TEXT = new Color(15, 23, 42);
    private static final Color MUTED = new Color(100, 116, 139);
    private static final Color NAIVE_COLOR = new Color(220, 38, 38);      // Red-600
    private static final Color OPTIMIZED_COLOR = new Color(16, 185, 129); // Emerald-500

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");

        Path csvPath = Path.of("benchmark_results", "results.csv");
        List<String> lines = Files.readAllLines(csvPath, StandardCharsets.UTF_8);

        List<String> xLabels = new ArrayList<>();
        List<Double> naiveLatency = new ArrayList<>();
        List<Double> optLatency = new ArrayList<>();
        List<Double> naiveDpMillions = new ArrayList<>();
        List<Double> optDpMillions = new ArrayList<>();
        List<Double> naiveMemMB = new ArrayList<>();
        List<Double> optMemMB = new ArrayList<>();

        for (int i = 1; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty()) continue;
            String[] p = line.split(",");

            int size = Integer.parseInt(p[0]);
            xLabels.add(formatSize(size));
            naiveLatency.add(Double.parseDouble(p[3]));
            optLatency.add(Double.parseDouble(p[4]));
            naiveDpMillions.add(Double.parseDouble(p[7]) / 1_000_000.0);
            optDpMillions.add(Double.parseDouble(p[8]) / 1_000_000.0);
            naiveMemMB.add(Double.parseDouble(p[14]));
            optMemMB.add(Double.parseDouble(p[15]));
        }

        Path outDir = Path.of("benchmark_results");
        renderChart(
                outDir.resolve("latency_vs_size.png"),
                "Average Query Latency vs. Dictionary Size",
                "Naive (2D DP, full scan) vs. Optimized (length filter + rolling-row DP)",
                "Dictionary Size (words)",
                "Avg Latency / Query (ms)",
                xLabels, naiveLatency, optLatency,
                "%.1f");

        renderChart(
                outDir.resolve("dp_calcs_vs_size.png"),
                "Total DP Calculations vs. Dictionary Size",
                "500 queries total per size (100 queries x 5 repetitions, maxDistance = 2)",
                "Dictionary Size (words)",
                "Total DP Calculations (millions)",
                xLabels, naiveDpMillions, optDpMillions,
                "%.1fM");

        renderChart(
                outDir.resolve("dp_memory_vs_size.png"),
                "Cumulative DP Table Memory Allocated vs. Dictionary Size",
                "Total auxiliary DP buffer memory allocated across 500 queries (GB)",
                "Dictionary Size (words)",
                "Cumulative DP Memory (GB)",
                xLabels,
                divideAll(naiveMemMB, 1024.0),
                divideAll(optMemMB, 1024.0),
                "%.1fG");

        System.out.println("Generated charts:");
        System.out.println("  - " + outDir.resolve("latency_vs_size.png"));
        System.out.println("  - " + outDir.resolve("dp_calcs_vs_size.png"));
        System.out.println("  - " + outDir.resolve("dp_memory_vs_size.png"));
    }

    private static void renderChart(
            Path outputPath,
            String title,
            String subtitle,
            String xAxisLabel,
            String yAxisLabel,
            List<String> xLabels,
            List<Double> naiveVals,
            List<Double> optVals,
            String pointFormat) throws IOException {

        int width = 960;
        int height = 580;
        int padLeft = 105;
        int padRight = 55;
        int padTop = 115;
        int padBottom = 80;
        int plotW = width - padLeft - padRight;
        int plotH = height - padTop - padBottom;

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Background
        g.setColor(BG);
        g.fillRect(0, 0, width, height);

        // Title & subtitle
        g.setColor(TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 22));
        g.drawString(title, padLeft, 38);
        g.setColor(MUTED);
        g.setFont(new Font("SansSerif", Font.PLAIN, 14));
        g.drawString(subtitle, padLeft, 62);

        // Legend cleanly on its own row below subtitle
        drawLegend(g, padLeft, 86);

        // Compute Y max with headroom
        double maxVal = 0.0;
        for (double v : naiveVals) maxVal = Math.max(maxVal, v);
        for (double v : optVals) maxVal = Math.max(maxVal, v);
        double yMax = niceCeiling(maxVal * 1.15);

        // Horizontal grid lines + Y tick labels
        int ticks = 5;
        g.setFont(new Font("SansSerif", Font.PLAIN, 12));
        for (int t = 0; t <= ticks; t++) {
            double frac = (double) t / ticks;
            int y = padTop + plotH - (int) Math.round(frac * plotH);
            g.setColor(GRID);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(padLeft, y, padLeft + plotW, y);

            String label = String.format(Locale.ROOT, yMax >= 100 ? "%.0f" : "%.1f", yMax * frac);
            FontMetrics fm = g.getFontMetrics();
            g.setColor(MUTED);
            g.drawString(label, padLeft - fm.stringWidth(label) - 12, y + 4);
        }

        // Axes
        g.setColor(AXIS);
        g.setStroke(new BasicStroke(1.5f));
        g.drawLine(padLeft, padTop, padLeft, padTop + plotH);
        g.drawLine(padLeft, padTop + plotH, padLeft + plotW, padTop + plotH);

        // X positions (evenly spaced categories for readability across 1K..500K)
        int n = xLabels.size();
        int[] xs = new int[n];
        for (int i = 0; i < n; i++) {
            xs[i] = (n == 1)
                    ? padLeft + plotW / 2
                    : padLeft + (int) Math.round((double) i * plotW / (n - 1));
            g.setColor(GRID);
            g.setStroke(new BasicStroke(1f));
            g.drawLine(xs[i], padTop, xs[i], padTop + plotH);

            FontMetrics fm = g.getFontMetrics();
            g.setColor(TEXT);
            g.setFont(new Font("SansSerif", Font.BOLD, 12));
            String xl = xLabels.get(i);
            g.drawString(xl, xs[i] - fm.stringWidth(xl) / 2, padTop + plotH + 24);
        }

        // Draw series
        drawSeries(g, xs, naiveVals, yMax, padTop, plotH, NAIVE_COLOR, pointFormat, true);
        drawSeries(g, xs, optVals, yMax, padTop, plotH, OPTIMIZED_COLOR, pointFormat, false);

        // Axis labels
        g.setColor(TEXT);
        g.setFont(new Font("SansSerif", Font.BOLD, 14));
        FontMetrics xfm = g.getFontMetrics();
        g.drawString(xAxisLabel, padLeft + (plotW - xfm.stringWidth(xAxisLabel)) / 2, height - 26);

        Graphics2D gRot = (Graphics2D) g.create();
        gRot.rotate(-Math.PI / 2);
        FontMetrics yfm = gRot.getFontMetrics();
        gRot.drawString(yAxisLabel, -(padTop + (plotH + yfm.stringWidth(yAxisLabel)) / 2), 28);
        gRot.dispose();

        g.dispose();
        ImageIO.write(img, "png", outputPath.toFile());
    }

    private static void drawLegend(Graphics2D g, int x, int y) {
        g.setFont(new Font("SansSerif", Font.BOLD, 13));
        g.setColor(NAIVE_COLOR);
        g.fillRect(x, y, 16, 4);
        g.setColor(TEXT);
        g.drawString("Naive (2D DP)", x + 22, y + 6);

        g.setColor(OPTIMIZED_COLOR);
        g.fillRect(x + 145, y, 16, 4);
        g.setColor(TEXT);
        g.drawString("Optimized (Filter + 1D)", x + 167, y + 6);
    }

    private static void drawSeries(
            Graphics2D g,
            int[] xs,
            List<Double> vals,
            double yMax,
            int padTop,
            int plotH,
            Color color,
            String pointFormat,
            boolean labelAbove) {

        int n = vals.size();
        int[] ys = new int[n];
        for (int i = 0; i < n; i++) {
            double frac = (yMax > 0) ? vals.get(i) / yMax : 0.0;
            ys[i] = padTop + plotH - (int) Math.round(frac * plotH);
        }

        // Line segments
        g.setColor(color);
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < n - 1; i++) {
            g.drawLine(xs[i], ys[i], xs[i + 1], ys[i + 1]);
        }

        // Data points & labels
        g.setFont(new Font("SansSerif", Font.BOLD, 11));
        FontMetrics fm = g.getFontMetrics();
        for (int i = 0; i < n; i++) {
            g.setColor(Color.WHITE);
            g.fillOval(xs[i] - 6, ys[i] - 6, 12, 12);
            g.setColor(color);
            g.fillOval(xs[i] - 4, ys[i] - 4, 8, 8);

            // Show value labels on last 3 points (or all if >= 5% of max) to avoid clutter
            if (i >= n - 3 || vals.get(i) >= yMax * 0.06) {
                String lbl = String.format(Locale.ROOT, pointFormat, vals.get(i));
                int tw = fm.stringWidth(lbl);
                int lx = xs[i] - tw / 2;
                boolean nearBottom = ys[i] > padTop + plotH - 36;
                int ly = (labelAbove || nearBottom) ? ys[i] - 12 : ys[i] + 20;

                // Subtle white pill behind label for clean legibility over grid/lines
                g.setColor(new Color(255, 255, 255, 230));
                g.fillRect(lx - 3, ly - fm.getAscent() + 1, tw + 6, fm.getAscent() + 2);
                g.setColor(color);
                g.drawString(lbl, lx, ly);
            }
        }
    }

    private static double niceCeiling(double value) {
        if (value <= 0) return 1.0;
        double exp = Math.floor(Math.log10(value));
        double base = Math.pow(10, exp);
        double frac = value / base;
        double[] steps = {1.0, 1.5, 2.0, 2.5, 3.0, 4.0, 5.0, 6.0, 8.0, 10.0};
        for (double step : steps) {
            if (frac <= step) {
                return step * base;
            }
        }
        return 10.0 * base;
    }

    private static List<Double> divideAll(List<Double> values, double divisor) {
        List<Double> out = new ArrayList<>(values.size());
        for (double v : values) {
            out.add(v / divisor);
        }
        return out;
    }

    private static String formatSize(int size) {
        if (size >= 1000) {
            return (size / 1000) + "K";
        }
        return String.valueOf(size);
    }
}
