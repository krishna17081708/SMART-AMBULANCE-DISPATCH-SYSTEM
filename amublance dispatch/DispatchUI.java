import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.io.*;
import java.time.*;
import java.util.*;
import java.util.List;

/**
 * DispatchUI.java
 * ─────────────────────────────────────────────────────────────
 * Full Swing frontend — Smart Ambulance Dispatch System
 *
 * Tabs:
 *   1. DISPATCH    — Register form, priority queue, fleet cards
 *   2. MAP & PATH  — Zone heat map + Dijkstra full path table
 *   3. STATISTICS  — Dashboard: TSI chart, zone bars, peak hour
 * ─────────────────────────────────────────────────────────────
 */
public class DispatchUI extends JFrame {

    // ── Palette ──────────────────────────────────────────────────
    static final Color C_BG       = new Color(7,   11,  22);
    static final Color C_CARD     = new Color(13,  19,  36);
    static final Color C_CARD2    = new Color(18,  26,  46);
    static final Color C_INPUT    = new Color(22,  30,  52);
    static final Color C_ROW_A    = new Color(16,  24,  42);
    static final Color C_ROW_B    = new Color(21,  30,  52);
    static final Color C_RED      = new Color(220,  50,  50);
    static final Color C_RED2     = new Color(160,  30,  30);
    static final Color C_TEAL     = new Color( 20, 215, 195);
    static final Color C_TEAL2    = new Color( 12,  95,  88);
    static final Color C_AMBER    = new Color(255, 185,  40);
    static final Color C_GREEN    = new Color( 40, 210, 105);
    static final Color C_BLUE     = new Color(100, 165, 255);
    static final Color C_PURPLE   = new Color(165, 120, 255);
    static final Color C_TX1      = new Color(228, 236, 255);
    static final Color C_TX2      = new Color(140, 158, 196);
    static final Color C_TX3      = new Color( 68,  90, 130);
    static final Color C_BORDER   = new Color( 30,  44,  72);

    // Zone heat colors (cold → hot)
    static final Color[] HEAT = {
        new Color( 20, 180, 120),   // A – cool green
        new Color( 60, 160, 210),   // B – blue
        new Color(220, 170,  30),   // C – amber (hot)
        new Color(190, 100,  30),   // D – orange
        new Color(210,  40,  40),   // E – red (extreme)
    };

    // ── Fonts ─────────────────────────────────────────────────────
    static final Font F_DISPLAY = new Font("Segoe UI", Font.BOLD,  42);
    static final Font F_TITLE   = new Font("Segoe UI", Font.BOLD,  20);
    static final Font F_HEAD    = new Font("Segoe UI", Font.BOLD,  13);
    static final Font F_BODY    = new Font("Segoe UI", Font.PLAIN, 13);
    static final Font F_SM      = new Font("Segoe UI", Font.PLAIN, 11);
    static final Font F_SMB     = new Font("Segoe UI", Font.BOLD,  11);
    static final Font F_MONO    = new Font("Consolas",  Font.PLAIN, 12);
    static final Font F_MONOB   = new Font("Consolas",  Font.BOLD,  15);
    static final Font F_MONOBIG = new Font("Consolas",  Font.BOLD,  28);

    // ── State ─────────────────────────────────────────────────────
    private DispatchService      svc;
    private JTextField           tfName;
    private JSpinner             spSev, spDist, spHour;
    private JComboBox<String>    cbZone;
    private JLabel               lblTsiVal, lblTsiPeriod;
    private DefaultTableModel    queueModel;
    private JTable               queueTable;
    private JPanel               fleetRow;
    private JTextArea            logArea;
    // Stats tab
    private JPanel               tsiBarPanel, zoneBarPanel, hourBarPanel;
    private JLabel               statAvg, statMax, statTotal, statBusiest, statPeak, statTrips;
    // Map tab
    private HeatMapPanel         heatMap;
    private DefaultTableModel    dijkModel;
    private JTextArea            pathResultArea;
    // Header pills
    private JLabel               pillQ, pillW, pillD, pillT;

    // ═══════════════════════════════════════════════════════════
    public DispatchUI() {
        svc = new DispatchService();
        setTitle("Smart Ambulance Dispatch System  ·  Patch Coders  ·  DAA-IV-T205");
        setSize(1540, 940);
        setMinimumSize(new Dimension(1300, 800));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(C_BG);
        buildUI();
        seedData();
        refreshAll();
        setVisible(true);
    }

    // ═══════════════════════════════════════════════════════════
    //  ROOT LAYOUT
    // ═══════════════════════════════════════════════════════════
    private void buildUI() {
        setLayout(new BorderLayout(0, 0));
        add(buildHeader(), BorderLayout.NORTH);

        // Tabbed pane
        JTabbedPane tabs = new JTabbedPane(JTabbedPane.TOP);
        tabs.setBackground(C_BG);
        tabs.setForeground(C_TX1);
        tabs.setFont(F_HEAD);
        tabs.setBorder(BorderFactory.createEmptyBorder(0,0,0,0));

        UIManager.put("TabbedPane.selected",         C_CARD2);
        UIManager.put("TabbedPane.background",        C_BG);
        UIManager.put("TabbedPane.foreground",        C_TX2);
        UIManager.put("TabbedPane.selectedForeground",C_TEAL);
        UIManager.put("TabbedPane.contentBorderInsets", new Insets(0,0,0,0));

        tabs.addTab("  🚑  DISPATCH  ", buildDispatchTab());
        tabs.addTab("  🗺  MAP & PATH  ", buildMapTab());
        tabs.addTab("  📊  STATISTICS  ", buildStatsTab());

        add(tabs, BorderLayout.CENTER);
        add(buildFooter(), BorderLayout.SOUTH);
    }

    // ── Header ──────────────────────────────────────────────────
    private JPanel buildHeader() {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(C_CARD);
        p.setBorder(new MatteBorder(0, 0, 3, 0, C_RED));
        p.setPreferredSize(new Dimension(0, 72));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 14));
        left.setOpaque(false);

        JLabel cross = new JLabel("✚");
        cross.setFont(new Font("Segoe UI", Font.BOLD, 40));
        cross.setForeground(C_RED);

        JPanel titles = new JPanel();
        titles.setLayout(new BoxLayout(titles, BoxLayout.Y_AXIS));
        titles.setOpaque(false);
        JLabel t1 = new JLabel("Smart Ambulance Dispatch System");
        t1.setFont(F_TITLE); t1.setForeground(C_TX1);
        JLabel t2 = new JLabel("Patch Coders  ·  DAA-IV-T205  ·  Max-Heap  +  Dijkstra  +  TSI Algorithm");
        t2.setFont(F_SM); t2.setForeground(C_TX2);
        titles.add(t1); titles.add(Box.createVerticalStrut(2)); titles.add(t2);

        left.add(cross); left.add(titles);
        p.add(left, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 18));
        right.setOpaque(false);
        pillQ = makePill("Queue",   "0", C_TEAL);
        pillW = makePill("Waiting", "0", C_AMBER);
        pillD = makePill("On Duty", "0", C_RED);
        pillT = makePill("Trips",   "0", C_GREEN);
        JLabel clock = new JLabel("00:00:00");
        clock.setFont(new Font("Consolas", Font.BOLD, 18));
        clock.setForeground(C_TEAL);
        clock.setBorder(BorderFactory.createEmptyBorder(0, 16, 0, 10));
        new javax.swing.Timer(1000, e -> {
            LocalTime n = LocalTime.now();
            clock.setText(String.format("%02d:%02d:%02d", n.getHour(), n.getMinute(), n.getSecond()));
        }).start();
        right.add(pillQ); right.add(pillW); right.add(pillD); right.add(pillT); right.add(clock);
        p.add(right, BorderLayout.EAST);
        return p;
    }

    // ═══════════════════════════════════════════════════════════
    //  TAB 1 — DISPATCH
    // ═══════════════════════════════════════════════════════════
    private JPanel buildDispatchTab() {
        JPanel p = new JPanel(new BorderLayout(14, 0));
        p.setBackground(C_BG);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 8, 14));

        p.add(buildFormPanel(),   BorderLayout.WEST);
        p.add(buildQueuePanel(),  BorderLayout.CENTER);
        p.add(buildLogPanel(),    BorderLayout.EAST);
        return p;
    }

    // ── Left: Register form ──────────────────────────────────────
    private JPanel buildFormPanel() {
        JPanel col = new JPanel();
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBackground(C_BG);
        col.setPreferredSize(new Dimension(305, 0));

        col.add(secHead("✚  New Emergency", C_RED));
        col.add(vg(10));

        JPanel form = cardBox();
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        form.add(fLabel("Patient / Caller Name", null));    form.add(vg(4));
        tfName = inputField();
        form.add(tfName);           form.add(vg(11));

        form.add(fLabel("Medical Severity", "1=minor  10=critical")); form.add(vg(4));
        spSev = mkSpinner(7, 1, 10, 1);
        spSev.addChangeListener(e -> updateTsi());
        form.add(spSev);            form.add(vg(11));

        form.add(fLabel("Distance (km)", "from hospital")); form.add(vg(4));
        spDist = mkSpinnerD(5.0, 0.5, 50.0, 0.5);
        spDist.addChangeListener(e -> updateTsi());
        form.add(spDist);           form.add(vg(11));

        form.add(fLabel("Zone", "traffic congestion factor")); form.add(vg(4));
        cbZone = mkCombo(new String[]{
            "A  —  Outskirts       ×1.0",
            "B  —  Suburban        ×1.2",
            "C  —  City Centre     ×1.5",
            "D  —  Industrial      ×1.3",
            "E  —  Market/Festival ×1.8"
        });
        cbZone.addActionListener(e -> updateTsi());
        form.add(cbZone);           form.add(vg(11));

        form.add(fLabel("Hour of Day", "24-hr clock")); form.add(vg(4));
        spHour = mkSpinner(8, 0, 23, 1);
        spHour.addChangeListener(e -> updateTsi());
        form.add(spHour);

        col.add(form);
        col.add(vg(12));

        // ── TSI Live Box ─────────────────────────────────────────
        JPanel tsiBox = new JPanel();
        tsiBox.setLayout(new BoxLayout(tsiBox, BoxLayout.Y_AXIS));
        tsiBox.setBackground(new Color(8, 28, 44));
        tsiBox.setBorder(new CompoundBorder(new LineBorder(C_TEAL2, 1),
                BorderFactory.createEmptyBorder(14, 18, 14, 18)));
        tsiBox.setMaximumSize(new Dimension(Integer.MAX_VALUE, 105));
        tsiBox.setAlignmentX(LEFT_ALIGNMENT);

        JLabel tHead = new JLabel("PREDICTED TSI SCORE");
        tHead.setFont(F_SMB); tHead.setForeground(C_TX2); tHead.setAlignmentX(LEFT_ALIGNMENT);

        lblTsiVal = new JLabel("—");
        lblTsiVal.setFont(F_MONOBIG); lblTsiVal.setForeground(C_TEAL);
        lblTsiVal.setAlignmentX(LEFT_ALIGNMENT);

        lblTsiPeriod = new JLabel(" ");
        lblTsiPeriod.setFont(F_SM); lblTsiPeriod.setForeground(C_AMBER);
        lblTsiPeriod.setAlignmentX(LEFT_ALIGNMENT);

        tsiBox.add(tHead); tsiBox.add(Box.createVerticalStrut(3));
        tsiBox.add(lblTsiVal); tsiBox.add(lblTsiPeriod);
        col.add(tsiBox);
        col.add(vg(12));

        // Buttons
        JButton btnReg  = bigBtn("  ✚  REGISTER & DISPATCH", C_RED, new Color(175, 35, 35));
        JButton btnPath = bigBtn("  ⬡  VIEW IN MAP & PATH",  new Color(22,72,150), new Color(32,105,205));
        btnReg.addActionListener(e -> register());
        btnPath.addActionListener(e -> {
            // switch to map tab
            JTabbedPane tp = (JTabbedPane) SwingUtilities.getAncestorOfClass(JTabbedPane.class, btnPath);
            if (tp != null) tp.setSelectedIndex(1);
        });
        col.add(btnReg);  col.add(vg(8));
        col.add(btnPath); col.add(vg(16));

        // Formula
        col.add(formulaPanel());
        col.add(Box.createVerticalGlue());

        updateTsi();
        return col;
    }

    // ── Centre: Priority Queue + Fleet ──────────────────────────
    private JPanel buildQueuePanel() {
        JPanel col = new JPanel(new GridBagLayout());
        col.setBackground(C_BG);
        GridBagConstraints g = new GridBagConstraints();
        g.fill = GridBagConstraints.BOTH; g.weightx = 1; g.gridx = 0;

        // Queue table
        g.gridy=0; g.weighty=0.56; g.insets=new Insets(0,0,14,0);
        col.add(buildQueueTable(), g);

        // Fleet cards
        g.gridy=1; g.weighty=0.44; g.insets=new Insets(0,0,0,0);
        col.add(buildFleetSection(), g);

        return col;
    }

    private JPanel buildQueueTable() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setBackground(C_BG);
        wrap.add(secHead("⬆  Emergency Priority Queue  (Max-Heap — highest TSI dispatched first)", C_TEAL), BorderLayout.NORTH);

        String[] cols = {"#","ID","Patient","Severity","Distance","Zone","Time Period","TSI","Status"};
        queueModel = new DefaultTableModel(cols, 0) {
            public boolean isCellEditable(int r, int c) { return false; }
        };
        queueTable = new JTable(queueModel);
        styleTable(queueTable, new int[]{36,48,158,72,80,58,168,82,94});

        queueTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            public Component getTableCellRendererComponent(
                    JTable t, Object v, boolean sel, boolean foc, int r, int c) {
                super.getTableCellRendererComponent(t,v,sel,foc,r,c);
                String st = (String)t.getModel().getValueAt(r,8);
                setBackground(sel ? new Color(36,65,115) : (r%2==0?C_ROW_A:C_ROW_B));
                setForeground(C_TX1); setFont(F_BODY);
                setBorder(BorderFactory.createEmptyBorder(0,8,0,8));
                setHorizontalAlignment(LEFT);
                if(c==0){setForeground(C_TX3);setHorizontalAlignment(CENTER);setFont(F_SM);}
                if(c==7){setForeground(C_TEAL);setFont(F_MONOB);setHorizontalAlignment(CENTER);}
                if(c==8){
                    if("WAITING".equals(v)){setForeground(C_AMBER);setFont(F_HEAD);}
                    else if("DISPATCHED".equals(v)){setForeground(C_GREEN);setFont(F_HEAD);}
                    else{setForeground(C_TX3);}
                }
                return this;
            }
        });

        JScrollPane sp = cleanScroll(queueTable);
        sp.setBorder(new LineBorder(C_BORDER, 1));
        wrap.add(sp, BorderLayout.CENTER);
        return wrap;
    }

    private JPanel buildFleetSection() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setBackground(C_BG);
        wrap.add(secHead("🚑  Fleet Status — 4 Ambulance Units", C_GREEN), BorderLayout.NORTH);
        fleetRow = new JPanel(new GridLayout(1, 4, 12, 0));
        fleetRow.setBackground(C_BG);
        buildFleetCards();
        wrap.add(fleetRow, BorderLayout.CENTER);
        return wrap;
    }

    private void buildFleetCards() {
        fleetRow.removeAll();
        for (Ambulance a : svc.getFleet()) {
            boolean avail    = a.isAvailable();
            Color   cardBg   = avail ? new Color(10,28,17)  : new Color(32,10,10);
            Color   bdrCol   = avail ? new Color(25,90,45)  : new Color(100,25,25);
            Color   statusC  = avail ? C_GREEN : C_RED;
            Emergency job    = a.getCurrentJob();

            JPanel card = new JPanel();
            card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
            card.setBackground(cardBg);
            card.setBorder(new CompoundBorder(new LineBorder(bdrCol, 1),
                    BorderFactory.createEmptyBorder(16,14,12,14)));

            JLabel lUnit = new JLabel(a.getLabel());
            lUnit.setFont(F_MONOB); lUnit.setForeground(C_TEAL);
            lUnit.setAlignmentX(LEFT_ALIGNMENT);

            JSeparator sep = new JSeparator();
            sep.setForeground(bdrCol);
            sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
            sep.setAlignmentX(LEFT_ALIGNMENT);

            JLabel lStatus = new JLabel(avail ? "●  Available" : "●  On Duty");
            lStatus.setFont(F_HEAD); lStatus.setForeground(statusC);
            lStatus.setAlignmentX(LEFT_ALIGNMENT);

            JLabel lPat = new JLabel(job != null ? job.getPatientName() : "—");
            lPat.setFont(F_BODY); lPat.setForeground(C_TX2);
            lPat.setAlignmentX(LEFT_ALIGNMENT);

            JLabel lTsi = new JLabel(job != null ? String.format("TSI  %.2f", job.getTsi()) : " ");
            lTsi.setFont(new Font("Consolas", Font.BOLD, 13)); lTsi.setForeground(C_AMBER);
            lTsi.setAlignmentX(LEFT_ALIGNMENT);

            JLabel lZone = new JLabel(job != null ? Emergency.getZoneDescription(job.getZone()) : " ");
            lZone.setFont(F_SM); lZone.setForeground(C_TX3);
            lZone.setAlignmentX(LEFT_ALIGNMENT);

            JLabel lTrips = new JLabel("Trips: " + a.getTotalDispatches());
            lTrips.setFont(F_SM); lTrips.setForeground(C_TX3);
            lTrips.setAlignmentX(LEFT_ALIGNMENT);

            int ambId = a.getId();
            JButton rel = new JButton(avail ? "Idle" : "Release Unit");
            rel.setFont(F_SMB); rel.setEnabled(!avail);
            rel.setBackground(avail ? new Color(16,32,18) : new Color(88,20,20));
            rel.setForeground(avail ? C_TX3 : C_TX1);
            rel.setFocusPainted(false); rel.setBorderPainted(false);
            rel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 32));
            rel.setAlignmentX(LEFT_ALIGNMENT);
            rel.addActionListener(e -> { appendLog(svc.releaseAmbulance(ambId)); refreshAll(); });

            card.add(lUnit); card.add(vg(5)); card.add(sep); card.add(vg(8));
            card.add(lStatus); card.add(vg(4)); card.add(lPat);
            card.add(vg(2)); card.add(lTsi); card.add(vg(2)); card.add(lZone);
            card.add(Box.createVerticalGlue());
            card.add(lTrips); card.add(vg(6)); card.add(rel);

            fleetRow.add(card);
        }
        fleetRow.revalidate(); fleetRow.repaint();
    }

    // ── Right: Log ───────────────────────────────────────────────
    private JPanel buildLogPanel() {
        JPanel wrap = new JPanel(new BorderLayout(0, 10));
        wrap.setBackground(C_BG);
        wrap.setPreferredSize(new Dimension(330, 0));

        JPanel hd = new JPanel(new BorderLayout()); hd.setOpaque(false);
        hd.add(secHead("▶  Activity Log", C_TX2), BorderLayout.WEST);
        JButton clr = smallBtn("Clear");
        clr.addActionListener(e -> logArea.setText(""));
        hd.add(clr, BorderLayout.EAST);
        wrap.add(hd, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setFont(F_MONO); logArea.setBackground(C_CARD);
        logArea.setForeground(new Color(150,215,150));
        logArea.setEditable(false); logArea.setLineWrap(true); logArea.setWrapStyleWord(true);
        logArea.setBorder(BorderFactory.createEmptyBorder(12,14,12,14));
        JScrollPane sp = cleanScroll(logArea);
        sp.setBorder(new LineBorder(C_BORDER, 1));
        wrap.add(sp, BorderLayout.CENTER);
        return wrap;
    }

    // ═══════════════════════════════════════════════════════════
    //  TAB 2 — MAP & PATH
    // ═══════════════════════════════════════════════════════════
    private JPanel buildMapTab() {
        JPanel p = new JPanel(new BorderLayout(14, 14));
        p.setBackground(C_BG);
        p.setBorder(BorderFactory.createEmptyBorder(14, 14, 8, 14));

        // Left: heat map
        JPanel leftWrap = new JPanel(new BorderLayout(0,10));
        leftWrap.setBackground(C_BG);
        leftWrap.add(secHead("🗺  Zone Congestion Heat Map", C_AMBER), BorderLayout.NORTH);
        heatMap = new HeatMapPanel();
        heatMap.setPreferredSize(new Dimension(520, 460));
        heatMap.setBorder(new LineBorder(C_BORDER, 1));
        leftWrap.add(heatMap, BorderLayout.CENTER);

        // Right: Dijkstra controls + table
        JPanel rightWrap = new JPanel(new BorderLayout(0,12));
        rightWrap.setBackground(C_BG);

        // Controls row
        JPanel ctrl = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        ctrl.setOpaque(false);
        ctrl.add(secHead("⬡  Dijkstra — All-Node Distance Table from Hospital", C_TEAL));
        JComboBox<String> cbDijkZone = mkCombo(new String[]{
            "Zone A","Zone B","Zone C","Zone D","Zone E"});
        cbDijkZone.setMaximumSize(new Dimension(160, 32));
        ctrl.add(Box.createHorizontalStrut(10));
        ctrl.add(cbDijkZone);
        JButton btnRun = bigBtn("  Run Dijkstra  ", new Color(22,72,150), new Color(32,105,200));
        btnRun.setMaximumSize(new Dimension(150,36));
        ctrl.add(btnRun);
        rightWrap.add(ctrl, BorderLayout.NORTH);

        // Dijkstra table
        String[] dijkCols = {"Node","Shortest Dist (km)","Full Path (Hospital → Node)"};
        dijkModel = new DefaultTableModel(dijkCols, 0) {
            public boolean isCellEditable(int r,int c){return false;}
        };
        JTable dijkTable = new JTable(dijkModel);
        styleTable(dijkTable, new int[]{110,155,400});
        dijkTable.setRowHeight(32);
        dijkTable.setDefaultRenderer(Object.class, new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable t,Object v,boolean sel,boolean foc,int r,int c){
                super.getTableCellRendererComponent(t,v,sel,foc,r,c);
                setBackground(sel?new Color(36,65,115):(r%2==0?C_ROW_A:C_ROW_B));
                setForeground(C_TX1); setFont(F_BODY);
                setBorder(BorderFactory.createEmptyBorder(0,10,0,10));
                if(c==0){setForeground(C_TEAL);setFont(F_HEAD);}
                if(c==1){setForeground(C_AMBER);setFont(F_MONOB);setHorizontalAlignment(CENTER);}
                if(c==2){setForeground(C_BLUE);}
                return this;
            }
        });
        JScrollPane dijkSp = cleanScroll(dijkTable);
        dijkSp.setBorder(new LineBorder(C_BORDER,1));

        // Path result text
        pathResultArea = new JTextArea(4,0);
        pathResultArea.setFont(F_MONO); pathResultArea.setBackground(new Color(8,20,38));
        pathResultArea.setForeground(C_TEAL); pathResultArea.setEditable(false);
        pathResultArea.setBorder(BorderFactory.createEmptyBorder(12,14,12,14));
        pathResultArea.setText("Select a zone and click 'Run Dijkstra' to compute shortest paths.");
        JScrollPane pathSp = cleanScroll(pathResultArea);
        pathSp.setBorder(new LineBorder(C_TEAL2,1));
        pathSp.setPreferredSize(new Dimension(0,110));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, dijkSp, pathSp);
        split.setDividerLocation(300);
        split.setBackground(C_BG); split.setBorder(null);
        split.setDividerSize(4);
        rightWrap.add(split, BorderLayout.CENTER);

        btnRun.addActionListener(e -> runDijkstra(cbDijkZone, dijkModel));

        JSplitPane mainSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftWrap, rightWrap);
        mainSplit.setDividerLocation(530);
        mainSplit.setBackground(C_BG); mainSplit.setBorder(null); mainSplit.setDividerSize(4);
        p.add(mainSplit, BorderLayout.CENTER);
        return p;
    }

    // ═══════════════════════════════════════════════════════════
    //  TAB 3 — STATISTICS DASHBOARD
    // ═══════════════════════════════════════════════════════════
    private JPanel buildStatsTab() {
        JPanel p = new JPanel(new BorderLayout(14, 14));
        p.setBackground(C_BG);
        p.setBorder(BorderFactory.createEmptyBorder(14,14,8,14));

        // Top row: stat cards
        JPanel topRow = new JPanel(new GridLayout(1, 6, 12, 0));
        topRow.setBackground(C_BG);
        topRow.setPreferredSize(new Dimension(0, 110));

        statAvg     = new JLabel("0.00");
        statMax     = new JLabel("0.00");
        statTotal   = new JLabel("0");
        statTrips   = new JLabel("0");
        statBusiest = new JLabel("—");
        statPeak    = new JLabel("—");

        topRow.add(statCard("Avg TSI",     statAvg,     C_TEAL));
        topRow.add(statCard("Peak TSI",    statMax,     C_RED));
        topRow.add(statCard("Dispatched",  statTotal,   C_GREEN));
        topRow.add(statCard("Total Trips", statTrips,   C_PURPLE));
        topRow.add(statCard("Busiest Zone",statBusiest, C_AMBER));
        topRow.add(statCard("Peak Hour",   statPeak,    C_BLUE));
        p.add(topRow, BorderLayout.NORTH);

        // Bottom row: 3 bar charts
        JPanel charts = new JPanel(new GridLayout(1, 3, 14, 0));
        charts.setBackground(C_BG);

        // TSI history sparkline
        JPanel tsiWrap = new JPanel(new BorderLayout(0,10));
        tsiWrap.setBackground(C_BG);
        tsiWrap.add(secHead("📈  TSI History (Last Dispatches)", C_TEAL), BorderLayout.NORTH);
        tsiBarPanel = new BarChartPanel("TSI", C_TEAL, true);
        tsiBarPanel.setBorder(new LineBorder(C_BORDER,1));
        tsiWrap.add(tsiBarPanel, BorderLayout.CENTER);
        charts.add(tsiWrap);

        // Zone call counts
        JPanel zoneWrap = new JPanel(new BorderLayout(0,10));
        zoneWrap.setBackground(C_BG);
        zoneWrap.add(secHead("🗺  Calls by Zone", C_AMBER), BorderLayout.NORTH);
        zoneBarPanel = new BarChartPanel("Zone", C_AMBER, false);
        zoneBarPanel.setBorder(new LineBorder(C_BORDER,1));
        zoneWrap.add(zoneBarPanel, BorderLayout.CENTER);
        charts.add(zoneWrap);

        // Hour distribution
        JPanel hourWrap = new JPanel(new BorderLayout(0,10));
        hourWrap.setBackground(C_BG);
        hourWrap.add(secHead("⏰  Calls by Hour of Day", C_BLUE), BorderLayout.NORTH);
        hourBarPanel = new BarChartPanel("Hour", C_BLUE, false);
        hourBarPanel.setBorder(new LineBorder(C_BORDER,1));
        hourWrap.add(hourBarPanel, BorderLayout.CENTER);
        charts.add(hourWrap);

        p.add(charts, BorderLayout.CENTER);
        return p;
    }

    // ── Stat card widget ─────────────────────────────────────────
    private JPanel statCard(String label, JLabel valLabel, Color col) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(C_CARD);
        p.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                BorderFactory.createEmptyBorder(18,18,18,18)));

        JLabel lbl = new JLabel(label.toUpperCase());
        lbl.setFont(F_SMB); lbl.setForeground(C_TX2); lbl.setAlignmentX(LEFT_ALIGNMENT);

        // colour top accent bar
        JPanel accent = new JPanel();
        accent.setBackground(col);
        accent.setMaximumSize(new Dimension(Integer.MAX_VALUE, 3));
        accent.setAlignmentX(LEFT_ALIGNMENT);

        valLabel.setFont(new Font("Consolas", Font.BOLD, 26));
        valLabel.setForeground(col);
        valLabel.setAlignmentX(LEFT_ALIGNMENT);

        p.add(accent); p.add(vg(12)); p.add(lbl); p.add(vg(6)); p.add(valLabel);
        p.add(Box.createVerticalGlue());
        return p;
    }

    // ── Footer ───────────────────────────────────────────────────
    private JPanel buildFooter() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 7));
        bar.setBackground(new Color(9,13,26));
        bar.setBorder(new MatteBorder(1,0,0,0,C_BORDER));
        for (String tag : new String[]{
            "Max-Heap  O(log n) insert & extract-max",
            "Dijkstra with Predecessor Array  O(V²)",
            "TSI = (Severity×0.5) + (Dist×0.3) + (Traffic×0.2) × TimeMultiplier",
            "Level 1: Time Multipliers",
            "Level 2: Zone Congestion Map"}) {
            JLabel l = new JLabel(tag);
            l.setFont(F_SM); l.setForeground(C_TX3);
            l.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                    BorderFactory.createEmptyBorder(3,10,3,10)));
            bar.add(l);
        }
        return bar;
    }

    // ═══════════════════════════════════════════════════════════
    //  ACTIONS
    // ═══════════════════════════════════════════════════════════
    private void register() {
        String name = tfName.getText().trim();
        if (name.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Enter a patient name.", "Missing Input", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int    sev  = (Integer) spSev.getValue();
        double dist = (Double)  spDist.getValue();
        int    hour = (Integer) spHour.getValue();
        String zone = String.valueOf((char)('A' + cbZone.getSelectedIndex()));

        Emergency e = new Emergency(name, sev, dist, zone, hour);
        appendLog(svc.registerEmergency(e));
        tfName.setText("");
        refreshAll();
    }

    private void runDijkstra(JComboBox<String> cbZone2, DefaultTableModel model) {
        String zone = String.valueOf((char)('A' + cbZone2.getSelectedIndex()));
        String[][] rows = svc.getDijkstraTable(zone);
        model.setRowCount(0);
        for (String[] row : rows) model.addRow(row);
        pathResultArea.setText(svc.getDijkstraResult(zone));
        heatMap.setHighlightZone(zone);
        heatMap.repaint();
    }

    private void updateTsi() {
        try {
            int    sev  = (Integer) spSev.getValue();
            double dist = (Double)  spDist.getValue();
            int    hour = (Integer) spHour.getValue();
            String zone = String.valueOf((char)('A' + cbZone.getSelectedIndex()));
            double zf   = Emergency.getZoneCongestionFactor(zone);
            double tl   = dist * zf;
            double raw  = (sev*0.5)+(dist*0.3)+(tl*0.2);
            double tm   = Emergency.getTimeMultiplier(hour);
            double tsi  = Math.round(raw*tm*100.0)/100.0;
            lblTsiVal.setText(String.format("%.2f", tsi));
            String per  = tm==1.5?"⚠  Evening Rush  ×1.5":
                          tm==1.4?"⚠  Morning Rush  ×1.4":
                          tm==1.1?"   Late Night    ×1.1":
                                  "   Normal Hours  ×1.0";
            lblTsiPeriod.setText(per);
        } catch (Exception ex) { lblTsiVal.setText("—"); }
    }

    // ═══════════════════════════════════════════════════════════
    //  REFRESH
    // ═══════════════════════════════════════════════════════════
    private void refreshAll() {
        // Queue
        queueModel.setRowCount(0);
        List<Emergency> all = new ArrayList<>();
        PriorityQueue<Emergency> copy = svc.getHeap();
        while (!copy.isEmpty()) all.add(copy.poll());
        for (Emergency e : svc.getWaitingQueue()) all.add(e);
        all.sort((a,b) -> Double.compare(b.getTsi(),a.getTsi()));
        int rank=1;
        for (Emergency e : all) {
            queueModel.addRow(new Object[]{
                rank++,
                String.format("E#%02d",e.getId()),
                e.getPatientName(),
                e.getMedicalSeverity()+"/10",
                String.format("%.1f km",e.getDistance()),
                "Zone "+e.getZone(),
                e.getTimePeriodLabel(),
                String.format("%.2f",e.getTsi()),
                e.getStatus()
            });
        }

        // Fleet cards
        buildFleetCards();

        // Pills
        int heapSz = svc.getHeap().size();
        int waitSz = svc.getWaitingQueue().size();
        long onDuty = svc.getFleet().stream().filter(a->!a.isAvailable()).count();
        int trips = svc.getFleet().stream().mapToInt(Ambulance::getTotalDispatches).sum();
        setPill(pillQ,"Queue",   String.valueOf(heapSz));
        setPill(pillW,"Waiting", String.valueOf(waitSz));
        setPill(pillD,"On Duty", String.valueOf(onDuty));
        setPill(pillT,"Trips",   String.valueOf(trips));

        // Stats tab
        statAvg.setText(String.format("%.2f", svc.getAverageTSI()));
        statMax.setText(String.format("%.2f", svc.getMaxTSI()));
        statTotal.setText(String.valueOf(svc.getTotalDispatched()));
        statTrips.setText(String.valueOf(trips));
        statBusiest.setText(svc.getBusiestZone());
        int ph = svc.getPeakHour();
        statPeak.setText(String.format("%02d:00", ph));

        // Charts
        List<Emergency> hist = svc.getDispatchHistory();
        double[] tsiVals = hist.stream().mapToDouble(Emergency::getTsi).toArray();
        String[] tsiLabels = new String[tsiVals.length];
        for (int i=0;i<tsiLabels.length;i++) tsiLabels[i]="E"+(i+1);
        ((BarChartPanel)tsiBarPanel).setData(tsiLabels, tsiVals, HEAT);

        int[] zc = svc.getZoneCalls();
        double[] zcD = new double[5];
        for(int i=0;i<5;i++) zcD[i]=zc[i];
        ((BarChartPanel)zoneBarPanel).setData(
            new String[]{"A","B","C","D","E"}, zcD,
            new Color[]{HEAT[0],HEAT[1],HEAT[2],HEAT[3],HEAT[4]});

        int[] hc = svc.getHourCalls();
        double[] hcD = new double[24];
        String[] hLabels = new String[24];
        for(int i=0;i<24;i++){hcD[i]=hc[i];hLabels[i]=i%6==0?i+"h":"";}
        Color[] hColors = new Color[24];
        for(int i=0;i<24;i++){
            if(i>=17&&i<=20) hColors[i]=C_RED;
            else if(i>=6&&i<=9) hColors[i]=C_AMBER;
            else hColors[i]=C_BLUE;
        }
        ((BarChartPanel)hourBarPanel).setData(hLabels, hcD, hColors);

        // Heat map
        heatMap.setZoneCalls(svc.getZoneCalls());
        heatMap.repaint();
    }

    private void appendLog(String msg) {
        if (msg==null) return;
        String t = LocalTime.now().toString().substring(0,8);
        logArea.append("["+t+"]  "+msg+"\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }

    private void seedData() {
        Object[][] d = {
            {"Arjun Mehta",   9, 3.5, "C", 8},
            {"Priya Verma",   6, 7.0, "A", 14},
            {"Rakesh Gupta",  8, 5.0, "E", 18},
            {"Sunita Das",    5, 9.0, "B", 11},
        };
        for (Object[] r : d) {
            Emergency e = new Emergency((String)r[0],(int)r[1],(double)r[2],(String)r[3],(int)r[4]);
            appendLog(svc.registerEmergency(e));
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  INNER CLASS: Zone Heat Map Panel
    // ═══════════════════════════════════════════════════════════
    class HeatMapPanel extends JPanel {
        int[] zoneCalls = new int[5];
        String highlightZone = null;

        static final String[] ZONES  = {"A","B","C","D","E"};
        static final String[] LABELS = {"Outskirts","Suburban","City Centre","Industrial","Market/Festival"};
        static final double[] CONGESTION = {1.0, 1.2, 1.5, 1.3, 1.8};

        HeatMapPanel() { setBackground(C_CARD); }

        void setZoneCalls(int[] c) { this.zoneCalls = c; }
        void setHighlightZone(String z) { this.highlightZone = z; }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D) g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();

            // Background grid
            g.setColor(new Color(20,30,50));
            for (int x=0;x<w;x+=40) { g.drawLine(x,0,x,h); }
            for (int y=0;y<h;y+=40) { g.drawLine(0,y,w,y); }

            // Hospital node (centre-ish)
            int hx = w/2, hy = h/2;

            // Zone positions (arranged around hospital)
            int[][] zPos = {
                {hx-180, hy-120},  // A – top-left
                {hx+50,  hy-170},  // B – top-right
                {hx+170, hy+20},   // C – right
                {hx-170, hy+80},   // D – bottom-left
                {hx+60,  hy+150},  // E – bottom-right
            };

            int maxCalls = 1;
            for (int c : zoneCalls) if (c > maxCalls) maxCalls = c;

            // ── Draw roads (edges) ───────────────────────────────
            int[][] edges = {{0,1},{0,2},{0,4},{1,2},{1,3},{2,3},{2,4},{3,5},{4,5}};
            int[]   ekm   = {4,7,6,2,5,3,4,8,5};
            int[][] allPos = {{hx,hy},
                {zPos[0][0],zPos[0][1]},{zPos[1][0],zPos[1][1]},
                {zPos[2][0],zPos[2][1]},{zPos[3][0],zPos[3][1]},
                {zPos[4][0],zPos[4][1]}};

            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i=0;i<edges.length;i++) {
                int[] e = edges[i];
                int x1=allPos[e[0]][0], y1=allPos[e[0]][1];
                int x2=allPos[e[1]][0], y2=allPos[e[1]][1];
                g.setColor(new Color(40,60,95));
                g.drawLine(x1,y1,x2,y2);
                // km label
                int mx=(x1+x2)/2, my=(y1+y2)/2;
                g.setColor(new Color(60,85,130));
                g.setFont(new Font("Consolas",Font.PLAIN,10));
                g.drawString(ekm[i]+"km", mx+3, my-3);
            }

            // ── Draw zone nodes ──────────────────────────────────
            for (int i=0;i<5;i++) {
                int  cx    = zPos[i][0];
                int  cy    = zPos[i][1];
                int  calls = zoneCalls[i];
                float heat  = (float)calls / maxCalls;

                // Glow radius scales with calls
                int glowR = 45 + (int)(heat * 30);
                Color zoneCol = HEAT[i];

                // Glow
                for (int r=glowR;r>0;r-=4) {
                    float alpha = 0.06f * ((float)(glowR-r)/glowR) * (0.4f + heat*0.6f);
                    g.setColor(new Color(zoneCol.getRed()/255f, zoneCol.getGreen()/255f,
                            zoneCol.getBlue()/255f, alpha));
                    g.fillOval(cx-r, cy-r, r*2, r*2);
                }

                // Main circle — size indicates call count
                int nodeR = 30 + (int)(heat*18);
                boolean hl = ZONES[i].equals(highlightZone);
                if (hl) {
                    g.setColor(zoneCol);
                    g.setStroke(new BasicStroke(3f));
                    g.drawOval(cx-nodeR-4, cy-nodeR-4, (nodeR+4)*2, (nodeR+4)*2);
                }
                // Fill
                GradientPaint gp = new GradientPaint(
                        cx-nodeR, cy-nodeR, zoneCol.darker(),
                        cx+nodeR, cy+nodeR, zoneCol);
                g.setPaint(gp);
                g.fillOval(cx-nodeR, cy-nodeR, nodeR*2, nodeR*2);
                // Border
                g.setStroke(new BasicStroke(1.5f));
                g.setColor(zoneCol.brighter());
                g.drawOval(cx-nodeR, cy-nodeR, nodeR*2, nodeR*2);

                // Zone letter
                g.setColor(Color.WHITE);
                g.setFont(new Font("Segoe UI",Font.BOLD,16));
                FontMetrics fm = g.getFontMetrics();
                g.drawString("Z"+ZONES[i], cx-fm.stringWidth("Z"+ZONES[i])/2, cy+5);

                // Label below
                g.setFont(new Font("Segoe UI",Font.BOLD,11));
                g.setColor(zoneCol.brighter());
                String lbl = LABELS[i];
                g.drawString(lbl, cx-g.getFontMetrics().stringWidth(lbl)/2, cy+nodeR+16);

                // Congestion factor
                g.setFont(new Font("Consolas",Font.PLAIN,10));
                g.setColor(new Color(200,200,200));
                String cf = "×"+CONGESTION[i]+" | calls:"+calls;
                g.drawString(cf, cx-g.getFontMetrics().stringWidth(cf)/2, cy+nodeR+28);
            }

            // ── Hospital node ────────────────────────────────────
            int hr2 = 28;
            // Glow
            for (int r=60;r>0;r-=5) {
                float a = 0.04f * (60-r)/60f;
                g.setColor(new Color(1f,0.2f,0.2f,a));
                g.fillOval(hx-r,hy-r,r*2,r*2);
            }
            g.setColor(new Color(60,10,10));
            g.fillOval(hx-hr2,hy-hr2,hr2*2,hr2*2);
            g.setColor(C_RED); g.setStroke(new BasicStroke(2f));
            g.drawOval(hx-hr2,hy-hr2,hr2*2,hr2*2);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Segoe UI",Font.BOLD,11));
            FontMetrics fm2 = g.getFontMetrics();
            g.drawString("HOSP", hx-fm2.stringWidth("HOSP")/2, hy+4);

            // ── Legend ───────────────────────────────────────────
            int lx = 14, ly = h-110;
            g.setColor(new Color(15,25,45,200));
            g.fillRoundRect(lx-6, ly-20, 170, 105, 8, 8);
            g.setColor(C_BORDER); g.setStroke(new BasicStroke(1f));
            g.drawRoundRect(lx-6, ly-20, 170, 105, 8, 8);
            g.setFont(new Font("Segoe UI",Font.BOLD,11));
            g.setColor(C_TX2); g.drawString("ZONE HEAT LEGEND", lx, ly-4);
            for (int i=0;i<5;i++) {
                g.setColor(HEAT[i]);
                g.fillRoundRect(lx, ly+2+i*17, 12, 12, 3, 3);
                g.setColor(C_TX2);
                g.setFont(new Font("Segoe UI",Font.PLAIN,10));
                g.drawString("Zone "+ZONES[i]+" — "+LABELS[i]+" (×"+CONGESTION[i]+")", lx+18, ly+13+i*17);
            }
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  INNER CLASS: Bar Chart Panel
    // ═══════════════════════════════════════════════════════════
    class BarChartPanel extends JPanel {
        String[]  labels = {};
        double[]  values = {};
        Color[]   colors = {};
        String    title;
        Color     defaultColor;
        boolean   showValues;

        BarChartPanel(String title, Color col, boolean showVals) {
            this.title = title; this.defaultColor = col; this.showValues = showVals;
            setBackground(C_CARD);
        }

        void setData(String[] l, double[] v, Color[] c) {
            this.labels = l; this.values = v; this.colors = c;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g0) {
            super.paintComponent(g0);
            Graphics2D g = (Graphics2D)g0;
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth(), h = getHeight();
            int padL=42, padR=12, padT=20, padB=36;
            int chartW = w-padL-padR;
            int chartH = h-padT-padB;

            if (values.length == 0) {
                g.setColor(C_TX3); g.setFont(F_SM);
                g.drawString("No data yet", w/2-30, h/2);
                return;
            }

            double maxVal = 0.01;
            for (double v : values) if (v > maxVal) maxVal = v;

            // Background grid lines
            g.setColor(new Color(30,45,70));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                    1f, new float[]{3,4}, 0));
            int gridLines = 4;
            for (int i=0;i<=gridLines;i++) {
                int y = padT + chartH - (i * chartH/gridLines);
                g.drawLine(padL, y, padL+chartW, y);
                g.setColor(new Color(60,80,115));
                g.setFont(new Font("Consolas",Font.PLAIN,9));
                double gridVal = (maxVal * i) / gridLines;
                g.drawString(String.format("%.1f", gridVal), 2, y+4);
                g.setColor(new Color(30,45,70));
            }
            g.setStroke(new BasicStroke(1f));

            // Bars
            int n = values.length;
            int barW = Math.max(4, (chartW / n) - 3);
            int gap  = Math.max(1, (chartW - barW*n) / (n+1));

            for (int i=0;i<n;i++) {
                int bh = (int)((values[i]/maxVal)*chartH);
                int bx = padL + gap + i*(barW+gap);
                int by = padT + chartH - bh;
                Color col = (colors!=null && i<colors.length) ? colors[i] : defaultColor;

                // Gradient bar
                GradientPaint gp = new GradientPaint(bx,by,col.brighter(),bx,by+bh,col.darker());
                g.setPaint(gp);
                g.fillRoundRect(bx, by, barW, bh, 3, 3);

                // Top glow
                g.setColor(new Color(col.getRed(),col.getGreen(),col.getBlue(),80));
                g.fillRoundRect(bx, by, barW, Math.min(6,bh), 3, 3);

                // Value on top
                if (showValues && bh > 20) {
                    g.setFont(new Font("Consolas",Font.BOLD,9));
                    g.setColor(Color.WHITE);
                    String sv = String.format("%.1f",values[i]);
                    g.drawString(sv, bx+(barW-g.getFontMetrics().stringWidth(sv))/2, by-3);
                }

                // Label below
                if (!labels[i].isEmpty()) {
                    g.setColor(C_TX2);
                    g.setFont(new Font("Segoe UI",Font.PLAIN,9));
                    FontMetrics fm = g.getFontMetrics();
                    int lw = fm.stringWidth(labels[i]);
                    g.drawString(labels[i], bx+(barW-lw)/2, padT+chartH+14);
                }
            }

            // Axes
            g.setColor(C_BORDER);
            g.setStroke(new BasicStroke(1.5f));
            g.drawLine(padL, padT, padL, padT+chartH);
            g.drawLine(padL, padT+chartH, padL+chartW, padT+chartH);
        }
    }

    // ═══════════════════════════════════════════════════════════
    //  UI HELPERS
    // ═══════════════════════════════════════════════════════════
    private JLabel secHead(String text, Color col) {
        JLabel l = new JLabel(text); l.setFont(F_HEAD); l.setForeground(col); return l;
    }
    private JPanel cardBox() {
        JPanel p = new JPanel();
        p.setBackground(C_CARD); p.setAlignmentX(LEFT_ALIGNMENT);
        p.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                BorderFactory.createEmptyBorder(16,16,16,16)));
        return p;
    }
    private Component fLabel(String lbl, String hint) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false); p.setMaximumSize(new Dimension(Integer.MAX_VALUE,20));
        p.setAlignmentX(LEFT_ALIGNMENT);
        JLabel l = new JLabel(lbl); l.setFont(F_SMB); l.setForeground(C_TX2); p.add(l, BorderLayout.WEST);
        if (hint!=null) {
            JLabel h = new JLabel(hint); h.setFont(new Font("Segoe UI",Font.PLAIN,10));
            h.setForeground(C_TX3); p.add(h, BorderLayout.EAST);
        }
        return p;
    }
    private JTextField inputField() {
        JTextField tf = new JTextField();
        tf.setFont(F_BODY); tf.setBackground(C_INPUT); tf.setForeground(C_TX1);
        tf.setCaretColor(C_TEAL);
        tf.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                BorderFactory.createEmptyBorder(7,10,7,10)));
        tf.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));
        tf.setAlignmentX(LEFT_ALIGNMENT);
        return tf;
    }
    private JSpinner mkSpinner(int v,int mn,int mx,int st) {
        JSpinner sp=new JSpinner(new SpinnerNumberModel(v,mn,mx,st)); styleSpin(sp); return sp;
    }
    private JSpinner mkSpinnerD(double v,double mn,double mx,double st) {
        JSpinner sp=new JSpinner(new SpinnerNumberModel(v,mn,mx,st)); styleSpin(sp); return sp;
    }
    private void styleSpin(JSpinner sp) {
        sp.setBackground(C_INPUT); sp.setFont(F_BODY);
        sp.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));
        sp.setAlignmentX(LEFT_ALIGNMENT); sp.setBorder(new LineBorder(C_BORDER,1));
        JComponent ed = sp.getEditor();
        if (ed instanceof JSpinner.DefaultEditor) {
            JTextField tf=((JSpinner.DefaultEditor)ed).getTextField();
            tf.setBackground(C_INPUT); tf.setForeground(C_TX1); tf.setFont(F_BODY);
            tf.setCaretColor(C_TEAL);
            tf.setBorder(BorderFactory.createEmptyBorder(7,10,7,10));
        }
    }
    private JComboBox<String> mkCombo(String[] items) {
        JComboBox<String> cb=new JComboBox<>(items);
        cb.setBackground(C_INPUT); cb.setForeground(C_TX1); cb.setFont(F_BODY);
        cb.setMaximumSize(new Dimension(Integer.MAX_VALUE,38));
        cb.setAlignmentX(LEFT_ALIGNMENT); cb.setBorder(new LineBorder(C_BORDER,1));
        return cb;
    }
    private JButton bigBtn(String text,Color bg,Color hover) {
        JButton b=new JButton(text);
        b.setFont(F_HEAD); b.setBackground(bg); b.setForeground(Color.WHITE);
        b.setFocusPainted(false); b.setBorderPainted(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE,44));
        b.setAlignmentX(LEFT_ALIGNMENT);
        b.addMouseListener(new MouseAdapter(){
            public void mouseEntered(MouseEvent e){b.setBackground(hover);}
            public void mouseExited(MouseEvent e){b.setBackground(bg);}
        });
        return b;
    }
    private JButton smallBtn(String text) {
        JButton b=new JButton(text);
        b.setFont(F_SM); b.setBackground(new Color(22,32,52)); b.setForeground(C_TX2);
        b.setFocusPainted(false);
        b.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                BorderFactory.createEmptyBorder(3,10,3,10)));
        return b;
    }
    private JPanel formulaPanel() {
        JPanel p=new JPanel(); p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));
        p.setBackground(new Color(12,20,36));
        p.setBorder(new CompoundBorder(new LineBorder(C_BORDER,1),
                BorderFactory.createEmptyBorder(12,14,12,14)));
        p.setAlignmentX(LEFT_ALIGNMENT);
        JLabel hd=new JLabel("TSI Formula"); hd.setFont(F_SMB); hd.setForeground(C_AMBER);
        hd.setAlignmentX(LEFT_ALIGNMENT); p.add(hd); p.add(vg(8));
        for (String line:new String[]{
            "trafficLoad = distance × zoneFactor","",
            "rawTSI = (severity  × 0.5)",
            "       + (distance  × 0.3)",
            "       + (traffic   × 0.2)","",
            "finalTSI = rawTSI × timeMultiplier"}) {
            JLabel l=new JLabel(line.isEmpty()?" ":line);
            l.setFont(new Font("Consolas",Font.PLAIN,11));
            l.setForeground(C_BLUE); l.setAlignmentX(LEFT_ALIGNMENT); p.add(l);
        }
        return p;
    }
    private void styleTable(JTable t,int[] w) {
        t.setBackground(C_CARD); t.setForeground(C_TX1); t.setFont(F_BODY);
        t.setRowHeight(32); t.setShowGrid(false);
        t.setIntercellSpacing(new Dimension(0,2));
        t.setSelectionBackground(new Color(34,62,112));
        t.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JTableHeader h=t.getTableHeader();
        h.setBackground(new Color(16,24,44)); h.setForeground(C_TEAL); h.setFont(F_HEAD);
        h.setBorder(new MatteBorder(0,0,2,0,C_TEAL2));
        h.setReorderingAllowed(false);
        ((DefaultTableCellRenderer)h.getDefaultRenderer()).setHorizontalAlignment(JLabel.LEFT);
        for(int i=0;i<w.length&&i<t.getColumnCount();i++)
            t.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
    }
    private JScrollPane cleanScroll(Component c) {
        JScrollPane sp=new JScrollPane(c);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getViewport().setBackground(C_CARD); sp.setBackground(C_CARD);
        return sp;
    }
    private JLabel makePill(String label,String val,Color col) {
        JLabel l=new JLabel(label+"  "+val); l.setFont(F_SM); l.setForeground(col);
        l.setBorder(new CompoundBorder(new LineBorder(col.darker(),1),
                BorderFactory.createEmptyBorder(4,12,4,12)));
        return l;
    }
    private void setPill(JLabel pill,String label,String val) { pill.setText(label+"  "+val); }
    private Component vg(int h){return Box.createRigidArea(new Dimension(0,h));}

    // ═══════════════════════════════════════════════════════════
    //  MAIN
    // ═══════════════════════════════════════════════════════════
    public static void main(String[] args) {
        try { UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName()); }
        catch (Exception ignored) {}
        UIManager.put("ScrollBar.thumb",              new Color(40,56,88));
        UIManager.put("ScrollBar.track",              C_CARD);
        UIManager.put("ComboBox.background",          C_INPUT);
        UIManager.put("ComboBox.foreground",          Color.WHITE);
        UIManager.put("ComboBox.selectionBackground", new Color(36,64,112));
        UIManager.put("ComboBox.selectionForeground", Color.WHITE);
        UIManager.put("OptionPane.background",        C_CARD);
        UIManager.put("TabbedPane.selected",          C_CARD2);
        UIManager.put("TabbedPane.background",        C_BG);
        UIManager.put("TabbedPane.foreground",        new Color(140,158,196));
        UIManager.put("TabbedPane.selectedForeground",new Color(20,215,195));
        UIManager.put("TabbedPane.tabAreaBackground", C_BG);
        SwingUtilities.invokeLater(DispatchUI::new);
    }
}
