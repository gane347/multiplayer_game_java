package client.flyweight;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;

import shared.tank.DefaultTankFactory;
import shared.tank.TankFactory;

public final class FlyweightDemo extends JFrame {
    private static final int[] TANK_COUNTS = {100, 1000, 5000};
    private static final int FIELD_W = 580;
    private static final int FIELD_H = 420;
    private static final int ANIMATION_LIMIT = 1000;   // above this many tanks per side the picture stays still

    private static final class DemoTank {
        final double x;
        final double y;
        final int size;
        double hullAngle;
        double turretAngle;
        final double hullSpin;
        final double turretSpin;
        final TankSprite sprite;

        DemoTank(Random random, int size, TankSprite sprite) {
            this.x = 10 + random.nextDouble() * (FIELD_W - 20 - size);
            this.y = 10 + random.nextDouble() * (FIELD_H - 20 - size);
            this.size = size;
            this.hullAngle = random.nextDouble() * Math.PI * 2;
            this.turretAngle = random.nextDouble() * Math.PI * 2;
            this.hullSpin = (random.nextDouble() - 0.5) * 0.04;
            this.turretSpin = (random.nextDouble() - 0.5) * 0.12;
            this.sprite = sprite;
        }
    }

    private record Result(String name, int tanks, double loadMillis, double heapMegabytes,
                          int imageObjects, double pixelMegabytes, int skinObjects) { }

    private final int[] tankSizes;
    private volatile int tankCount;
    private volatile List<DemoTank> standardTanks = List.of();
    private volatile List<DemoTank> flyweightTanks = List.of();
    private volatile Result standardResult;
    private volatile Result flyweightResult;
    private final AtomicInteger fieldsStillPainting = new AtomicInteger();

    private final JLabel status = new JLabel(" ");
    private final JButton runButton = new JButton("Run comparison");
    private final TankField standardField = new TankField("Standard: every tank loads its own images", () -> standardTanks);
    private final TankField flyweightField = new TankField("Flyweight: TankSkinFactory shares 2 skins", () -> flyweightTanks);
    private final ResultsPanel resultsPanel = new ResultsPanel();

    public FlyweightDemo(int initialCount) {
        super("Flyweight demo - tank skins");
        this.tankCount = initialCount;
        TankFactory tanks = new DefaultTankFactory();
        tankSizes = tanks.getTankTypes().stream().mapToInt(type -> tanks.createTank(type).getSize()).toArray();

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout(8, 8));
        add(createControls(), BorderLayout.NORTH);
        JPanel fields = new JPanel(new GridLayout(1, 2, 10, 0));
        fields.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
        fields.add(standardField);
        fields.add(flyweightField);
        add(fields, BorderLayout.CENTER);
        add(resultsPanel, BorderLayout.SOUTH);

        new Timer(60, event -> {
            if (fieldsStillPainting.get() > 0 || standardTanks.size() > ANIMATION_LIMIT) {
                return;
            }
            fieldsStillPainting.set(2);
            spin(standardTanks);
            spin(flyweightTanks);
            standardField.repaint();
            flyweightField.repaint();
        }).start();

        pack();
        setLocationRelativeTo(null);
    }

    private JPanel createControls() {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        controls.add(new JLabel("Tanks:"));
        ButtonGroup group = new ButtonGroup();
        for (int count : TANK_COUNTS) {
            JToggleButton button = new JToggleButton(String.valueOf(count), count == tankCount);
            button.addActionListener(event -> tankCount = count);
            group.add(button);
            controls.add(button);
        }
        runButton.addActionListener(event -> runComparison());
        controls.add(runButton);
        status.setFont(status.getFont().deriveFont(Font.BOLD));
        controls.add(status);
        return controls;
    }

    private static void spin(List<DemoTank> tanks) {
        for (DemoTank tank : tanks) {
            tank.hullAngle += tank.hullSpin;
            tank.turretAngle += tank.turretSpin;
        }
    }

    void runComparison() {
        int count = tankCount;
        runButton.setEnabled(false);
        new SwingWorker<Void, String>() {
            @Override
            protected Void doInBackground() {
                standardTanks = List.of();
                flyweightTanks = List.of();
                standardResult = null;
                flyweightResult = null;
                resultsPanel.repaint();

                publish("Warming up the image reader...");
                new UnsharedTankSkin("red");   // the first image load sets up ImageIO; don't count that for either side

                publish("Loading " + count + " tanks the standard way...");
                long baseline = usedHeapAfterGc();
                long start = System.nanoTime();
                List<DemoTank> standard = new ArrayList<>(count);
                Random random = new Random(42);
                for (int i = 0; i < count; i++) {
                    String team = i % 2 == 0 ? "red" : "blue";
                    standard.add(new DemoTank(random, tankSizes[i % tankSizes.length], new UnsharedTankSkin(team)));
                }
                double millis = (System.nanoTime() - start) / 1e6;
                double heap = (usedHeapAfterGc() - baseline) / 1048576.0;
                standardResult = measure("Standard", standard, millis, heap);
                standardTanks = standard;

                publish("Loading " + count + " tanks with the Flyweight...");
                TankSkinFactory factory = new TankSkinFactory();   // empty pool: its first loads are counted
                baseline = usedHeapAfterGc();
                start = System.nanoTime();
                List<DemoTank> flyweight = new ArrayList<>(count);
                random = new Random(42);
                for (int i = 0; i < count; i++) {
                    String team = i % 2 == 0 ? "red" : "blue";
                    flyweight.add(new DemoTank(random, tankSizes[i % tankSizes.length], factory.getSkin(team)));
                }
                millis = (System.nanoTime() - start) / 1e6;
                heap = (usedHeapAfterGc() - baseline) / 1048576.0;
                flyweightResult = measure("Flyweight", flyweight, millis, heap);
                flyweightTanks = flyweight;

                printToConsole(standardResult, flyweightResult);
                publish("Done: " + count + " tanks each side."
                        + (count > ANIMATION_LIMIT ? "  (animation off above " + ANIMATION_LIMIT + " tanks to keep the window responsive)" : ""));
                return null;
            }

            @Override
            protected void process(List<String> messages) {
                status.setText(messages.get(messages.size() - 1));
                resultsPanel.repaint();
            }

            @Override
            protected void done() {
                runButton.setEnabled(true);
                fieldsStillPainting.set(0);
                standardField.repaint();
                flyweightField.repaint();
                resultsPanel.repaint();
                try {
                    get();
                } catch (Exception exception) {
                    status.setText("Failed: " + exception.getCause());
                    exception.printStackTrace();
                }
            }
        }.execute();
    }

    private static Result measure(String name, List<DemoTank> tanks, double millis, double heapMegabytes) {
        Set<BufferedImage> images = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<TankSprite> skins = Collections.newSetFromMap(new IdentityHashMap<>());
        for (DemoTank tank : tanks) {
            skins.add(tank.sprite);
            if (tank.sprite instanceof TankSpriteProxy proxy && proxy.getRealSkin() != null) {
                images.add(proxy.getRealSkin().hullImage());
                images.add(proxy.getRealSkin().cannonImage());
            } else if (tank.sprite instanceof TankSkin shared) {
                images.add(shared.hullImage());
                images.add(shared.cannonImage());
            } else if (tank.sprite instanceof UnsharedTankSkin own) {
                images.add(own.hullImage());
                images.add(own.cannonImage());
            }
        }
        long pixelBytes = images.stream().mapToLong(SkinImages::bytes).sum();
        return new Result(name, tanks.size(), millis, Math.max(0, heapMegabytes), images.size(),
                pixelBytes / 1048576.0, skins.size());
    }

    private static long usedHeapAfterGc() {
        Runtime runtime = Runtime.getRuntime();
        for (int i = 0; i < 3; i++) {
            System.gc();
            try {
                Thread.sleep(80);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }
        return runtime.totalMemory() - runtime.freeMemory();
    }

    private static void printToConsole(Result standard, Result flyweight) {
        System.out.println();
        System.out.printf(Locale.ROOT, "%-14s %14s %14s%n", "", "Standard", "Flyweight");
        System.out.printf(Locale.ROOT, "%-14s %14d %14d%n", "Tanks", standard.tanks(), flyweight.tanks());
        System.out.printf(Locale.ROOT, "%-14s %11.1f ms %11.1f ms%n", "Load time", standard.loadMillis(), flyweight.loadMillis());
        System.out.printf(Locale.ROOT, "%-14s %11.2f MB %11.2f MB%n", "Heap used", standard.heapMegabytes(), flyweight.heapMegabytes());
        System.out.printf(Locale.ROOT, "%-14s %14d %14d%n", "Image objects", standard.imageObjects(), flyweight.imageObjects());
        System.out.printf(Locale.ROOT, "%-14s %11.2f MB %11.2f MB%n", "Pixel data", standard.pixelMegabytes(), flyweight.pixelMegabytes());
        System.out.printf(Locale.ROOT, "%-14s %14d %14d%n", "Skin objects", standard.skinObjects(), flyweight.skinObjects());
    }

    private final class TankField extends JPanel {
        private final String title;
        private final java.util.function.Supplier<List<DemoTank>> tanks;

        TankField(String title, java.util.function.Supplier<List<DemoTank>> tanks) {
            this.title = title;
            this.tanks = tanks;
            setPreferredSize(new Dimension(FIELD_W, FIELD_H + 24));
            setBackground(new Color(236, 238, 232));
            setBorder(BorderFactory.createLineBorder(new Color(160, 160, 160)));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics;
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.BLACK);
            g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
            g.drawString(title, 10, 18);
            g.translate(0, 24);
            for (DemoTank tank : tanks.get()) {
                tank.sprite.draw(g, tank.x, tank.y, tank.size, tank.hullAngle, tank.turretAngle);
            }
            fieldsStillPainting.updateAndGet(left -> Math.max(0, left - 1));
        }
    }

    private final class ResultsPanel extends JPanel {
        ResultsPanel() {
            setPreferredSize(new Dimension(1180, 230));
            setBackground(Color.WHITE);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = (Graphics2D) graphics;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Result standard = standardResult;
            Result flyweight = flyweightResult;
            g.setColor(Color.DARK_GRAY);
            if (standard == null || flyweight == null) {
                g.setFont(g.getFont().deriveFont(Font.PLAIN, 15f));
                g.drawString("Choose a number of tanks and press \"Run comparison\".", 20, 40);
                return;
            }
            Font plain = g.getFont().deriveFont(Font.PLAIN, 14f);
            Font bold = plain.deriveFont(Font.BOLD);
            String[][] rows = {
                    {"", "Standard", "Flyweight", ""},
                    {"Tanks", String.valueOf(standard.tanks()), String.valueOf(flyweight.tanks()), ""},
                    {"Load time", format("%.1f ms", standard.loadMillis()), format("%.1f ms", flyweight.loadMillis()),
                            times(standard.loadMillis(), flyweight.loadMillis(), "faster")},
                    {"Heap used", format("%.2f MB", standard.heapMegabytes()), format("%.2f MB", flyweight.heapMegabytes()),
                            times(standard.heapMegabytes(), flyweight.heapMegabytes(), "less memory")},
                    {"Image objects", String.valueOf(standard.imageObjects()), String.valueOf(flyweight.imageObjects()), ""},
                    {"Image pixel data", format("%.2f MB", standard.pixelMegabytes()), format("%.3f MB", flyweight.pixelMegabytes()), ""},
                    {"Skin objects", standard.skinObjects() + " UnsharedTankSkin", flyweight.skinObjects() + " TankSkin (pool)", ""},
            };
            int[] columns = {20, 170, 340, 510};
            int y = 30;
            for (int row = 0; row < rows.length; row++) {
                g.setFont(row == 0 ? bold : plain);
                for (int col = 0; col < rows[row].length; col++) {
                    g.setColor(col == 3 ? new Color(30, 130, 60) : Color.BLACK);
                    if (col == 3) {
                        g.setFont(bold);
                    }
                    g.drawString(rows[row][col], columns[col], y);
                    g.setFont(row == 0 ? bold : plain);
                }
                y += 27;
            }
            drawBars(g, 700, 20, "Load time (ms)", standard.loadMillis(), flyweight.loadMillis(), "%.1f ms");
            drawBars(g, 700, 120, "Heap used (MB)", standard.heapMegabytes(), flyweight.heapMegabytes(), "%.2f MB");
        }

        private void drawBars(Graphics2D g, int x, int y, String title, double standard, double flyweight, String unit) {
            int maxWidth = 300;
            double max = Math.max(standard, Math.max(flyweight, 1e-9));
            g.setColor(Color.BLACK);
            g.setFont(g.getFont().deriveFont(Font.BOLD, 13f));
            g.drawString(title, x, y + 12);
            g.setFont(g.getFont().deriveFont(Font.PLAIN, 12f));
            FontMetrics metrics = g.getFontMetrics();
            drawBar(g, x, y + 22, "Standard", standard, max, maxWidth, new Color(200, 70, 60), format(unit, standard), metrics);
            drawBar(g, x, y + 52, "Flyweight", flyweight, max, maxWidth, new Color(50, 140, 80), format(unit, flyweight), metrics);
        }

        private void drawBar(Graphics2D g, int x, int y, String label, double value, double max, int maxWidth,
                             Color colour, String text, FontMetrics metrics) {
            int width = Math.max(2, (int) Math.round(maxWidth * value / max));
            g.setColor(Color.DARK_GRAY);
            g.drawString(label, x, y + 16);
            g.setColor(colour);
            g.fillRect(x + 75, y + 3, width, 18);
            g.setColor(Color.BLACK);
            g.drawString(text, x + 75 + width + 6, y + 16);
        }

        private String times(double standard, double flyweight, String word) {
            if (flyweight <= 0.0001) {
                return "";
            }
            return String.format(Locale.ROOT, "%.0fx %s", standard / flyweight, word);
        }
    }

    private static String format(String pattern, double value) {
        return String.format(Locale.ROOT, pattern, value);
    }

    public static void main(String[] args) {
        int count = args.length > 0 ? Integer.parseInt(args[0]) : 1000;
        boolean autoRun = args.length > 0;
        SwingUtilities.invokeLater(() -> {
            FlyweightDemo demo = new FlyweightDemo(count);
            demo.setVisible(true);
            if (autoRun) {
                demo.runComparison();
            }
        });
    }
}
