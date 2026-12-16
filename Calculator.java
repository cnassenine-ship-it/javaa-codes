import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.HashMap;
import java.util.Map;

/**
 * Part 1 - Project 1: Interactive Calculator with custom design.
 *
 * Features: custom theme, animated buttons (hover + press/flash effect),
 * keyboard support, chained operations, divide-by-zero handling and a
 * history panel that logs every calculation.
 */
public class Calculator extends JFrame {

    // ---------- Theme (colors + fonts) ----------
    static final Color BG         = new Color(0x1E1E2E);
    static final Color DISPLAY_BG = new Color(0x11111B);
    static final Color TEXT       = new Color(0xCDD6F4);
    static final Color MUTED      = new Color(0x8A8FA8);
    static final Color NUM        = new Color(0x313244);
    static final Color FUNC       = new Color(0x585B70);
    static final Color OP         = new Color(0xFAB387);
    static final Color EQUALS     = new Color(0xA6E3A1);
    static final Font  DISPLAY_FONT = new Font("SansSerif", Font.BOLD, 40);
    static final Font  BUTTON_FONT  = new Font("SansSerif", Font.BOLD, 22);

    // Operator symbols (unicode escapes keep the source encoding-safe)
    static final String DIV = "\u00F7", MUL = "\u00D7", SUB = "\u2212";
    static final String BACK = "\u2190", NEG = "\u00B1";

    // ---------- Components ----------
    private JTextField display;
    private JLabel expressionLabel;
    private JTextArea history;
    private final Map<String, AnimatedButton> buttons = new HashMap<>();

    // ---------- Calculator state ----------
    private double accumulator = 0;
    private String pendingOp = null;
    private boolean startNew = true;   // next digit starts a fresh number
    private boolean error = false;

    public Calculator() {
        super("Calculator");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        getContentPane().setBackground(BG);
        setLayout(new BorderLayout(12, 12));
        ((JComponent) getContentPane()).setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));

        add(buildDisplay(), BorderLayout.NORTH);
        add(buildKeypad(), BorderLayout.CENTER);
        add(buildHistoryPanel(), BorderLayout.EAST);
        bindKeyboard();

        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    // ================= UI construction =================

    private JPanel buildDisplay() {
        expressionLabel = new JLabel(" ", SwingConstants.RIGHT);
        expressionLabel.setForeground(MUTED);
        expressionLabel.setFont(new Font("SansSerif", Font.PLAIN, 16));

        display = new JTextField("0");
        display.setEditable(false);
        display.setFocusable(false);
        display.setHorizontalAlignment(JTextField.RIGHT);
        display.setFont(DISPLAY_FONT);
        display.setForeground(TEXT);
        display.setBackground(DISPLAY_BG);
        display.setBorder(null);

        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(DISPLAY_BG);
        p.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        p.add(expressionLabel, BorderLayout.NORTH);
        p.add(display, BorderLayout.CENTER);
        return p;
    }

    private JPanel buildKeypad() {
        String[][] layout = {
            {"C", BACK, "%", DIV},
            {"7", "8", "9", MUL},
            {"4", "5", "6", SUB},
            {"1", "2", "3", "+"},
            {NEG, "0", ".", "="}
        };
        JPanel p = new JPanel(new GridLayout(5, 4, 8, 8));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(340, 400));

        for (String[] row : layout) {
            for (String key : row) {
                AnimatedButton b;
                if (key.equals("=")) {
                    b = new AnimatedButton(key, EQUALS, DISPLAY_BG);
                } else if (isOperator(key)) {
                    b = new AnimatedButton(key, OP, DISPLAY_BG);
                } else if (key.matches("[0-9.]")) {
                    b = new AnimatedButton(key, NUM, TEXT);
                } else {
                    b = new AnimatedButton(key, FUNC, TEXT);
                }
                b.addActionListener(e -> press(key));
                buttons.put(key, b);
                p.add(b);
            }
        }
        return p;
    }

    private JPanel buildHistoryPanel() {
        JLabel title = new JLabel("History");
        title.setForeground(TEXT);
        title.setFont(new Font("SansSerif", Font.BOLD, 16));

        history = new JTextArea();
        history.setEditable(false);
        history.setFocusable(false);
        history.setBackground(DISPLAY_BG);
        history.setForeground(TEXT);
        history.setFont(new Font("Monospaced", Font.PLAIN, 13));
        history.setMargin(new Insets(8, 8, 8, 8));
        JScrollPane scroll = new JScrollPane(history);
        scroll.setBorder(BorderFactory.createLineBorder(NUM));

        AnimatedButton clear = new AnimatedButton("Clear history", FUNC, TEXT);
        clear.setFont(new Font("SansSerif", Font.BOLD, 13));
        clear.setPreferredSize(new Dimension(100, 38));
        clear.addActionListener(e -> history.setText(""));

        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.setOpaque(false);
        p.setPreferredSize(new Dimension(220, 0));
        p.add(title, BorderLayout.NORTH);
        p.add(scroll, BorderLayout.CENTER);
        p.add(clear, BorderLayout.SOUTH);
        return p;
    }

    /** Physical keyboard support: each key "clicks" the matching on-screen button. */
    private void bindKeyboard() {
        for (char c : "0123456789.+-*/%".toCharArray()) {
            String key = switch (c) {
                case '/' -> DIV;
                case '*' -> MUL;
                case '-' -> SUB;
                default -> String.valueOf(c);
            };
            bind(KeyStroke.getKeyStroke(c), key);
        }
        bind(KeyStroke.getKeyStroke('='), "=");
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "=");
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0), BACK);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "C");
    }

    private void bind(KeyStroke stroke, String key) {
        String id = "key-" + key + "-" + stroke;
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, id);
        getRootPane().getActionMap().put(id, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                buttons.get(key).doClick(0);   // triggers press() + the button animation
            }
        });
    }

    // ================= Calculator logic =================

    private void press(String key) {
        if (error) clearAll();                       // any key recovers from "Error"
        if (key.matches("[0-9]"))      digit(key);
        else if (key.equals("."))      dot();
        else if (key.equals("C"))      clearAll();
        else if (key.equals(BACK))     backspace();
        else if (key.equals(NEG))      negate();
        else if (key.equals("%"))      percent();
        else if (key.equals("="))      equalsPressed();
        else if (isOperator(key))      operator(key);
    }

    private static boolean isOperator(String k) {
        return k.equals("+") || k.equals(SUB) || k.equals(MUL) || k.equals(DIV);
    }

    private void digit(String d) {
        String t = display.getText();
        if (startNew || t.equals("0")) { display.setText(d); startNew = false; }
        else if (t.length() < 15)      { display.setText(t + d); }
    }

    private void dot() {
        if (startNew) { display.setText("0."); startNew = false; }
        else if (!display.getText().contains(".")) display.setText(display.getText() + ".");
    }

    private void backspace() {
        if (startNew) return;
        String t = display.getText();
        t = t.length() > 1 ? t.substring(0, t.length() - 1) : "0";
        display.setText(t.equals("-") ? "0" : t);
    }

    private void negate() {
        String t = display.getText();
        if (t.equals("0")) return;
        display.setText(t.startsWith("-") ? t.substring(1) : "-" + t);
    }

    private void percent() {
        display.setText(format(current() / 100));
        startNew = true;
    }

    private void operator(String op) {
        double cur = current();
        if (pendingOp != null && !startNew) {        // chained: 2 + 3 + ...
            Double r = apply(accumulator, pendingOp, cur);
            if (r == null) { showError(); return; }
            accumulator = r;
        } else {
            accumulator = cur;
        }
        pendingOp = op;
        startNew = true;
        display.setText(format(accumulator));
        expressionLabel.setText(format(accumulator) + " " + op);
    }

    private void equalsPressed() {
        if (pendingOp == null) return;
        double b = current();
        String expr = format(accumulator) + " " + pendingOp + " " + format(b);
        Double r = apply(accumulator, pendingOp, b);
        if (r == null) { showError(); return; }

        String result = format(r);
        display.setText(result);
        expressionLabel.setText(expr + " =");
        history.append(expr + " = " + result + "\n");            // history log
        history.setCaretPosition(history.getDocument().getLength());

        accumulator = r;
        pendingOp = null;
        startNew = true;
    }

    /** Returns null on division by zero. */
    private Double apply(double a, String op, double b) {
        if (op.equals("+")) return a + b;
        if (op.equals(SUB)) return a - b;
        if (op.equals(MUL)) return a * b;
        if (op.equals(DIV)) return b == 0 ? null : a / b;
        return b;
    }

    private void showError() {
        display.setText("Error");
        expressionLabel.setText("Cannot divide by zero");
        error = true;
        pendingOp = null;
        startNew = true;
    }

    private void clearAll() {
        accumulator = 0;
        pendingOp = null;
        startNew = true;
        error = false;
        display.setText("0");
        expressionLabel.setText(" ");
    }

    private double current() { return Double.parseDouble(display.getText()); }

    /** 12 significant digits, no trailing zeros (0.1 + 0.2 shows 0.3). */
    private static String format(double v) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return "Error";
        return new BigDecimal(v).round(new MathContext(12)).stripTrailingZeros().toPlainString();
    }

    // ================= Custom-painted animated button =================

    static class AnimatedButton extends JButton {
        private final Color base;
        private float flash = 0f;          // 1 -> 0 fade after a click
        private boolean hover = false;
        private final Timer fade = new Timer(16, null);

        AnimatedButton(String text, Color base, Color foreground) {
            super(text);
            this.base = base;
            setForeground(foreground);
            setFont(BUTTON_FONT);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setFocusable(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            fade.addActionListener(e -> {
                flash = Math.max(0f, flash - 0.08f);
                if (flash == 0f) fade.stop();
                repaint();
            });
            addActionListener(e -> { flash = 1f; fade.start(); });
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true;  repaint(); }
                @Override public void mouseExited(MouseEvent e)  { hover = false; repaint(); }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            float t = Math.max(flash, getModel().isPressed() ? 1f : 0f);   // press intensity
            Color c = hover ? blend(base, Color.WHITE, 0.12f) : base;
            c = blend(c, Color.WHITE, 0.35f * t);                          // light flash
            int inset = Math.round(4 * t);                                 // shrink effect

            g2.setColor(c);
            g2.fillRoundRect(inset, inset, getWidth() - 2 * inset, getHeight() - 2 * inset, 18, 18);
            g2.dispose();
            super.paintComponent(g);                                        // draws the label
        }

        private static Color blend(Color a, Color b, float r) {
            return new Color(
                Math.round(a.getRed()   * (1 - r) + b.getRed()   * r),
                Math.round(a.getGreen() * (1 - r) + b.getGreen() * r),
                Math.round(a.getBlue()  * (1 - r) + b.getBlue()  * r));
        }
    }

    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) { }
        SwingUtilities.invokeLater(() -> new Calculator().setVisible(true));
    }
}