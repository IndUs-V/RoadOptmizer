import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;
import java.io.*;
import java.util.*;
import java.util.List;

public class CompactRoadOptimizer extends JFrame {
    private JPanel mapPanel;
    private JTextArea reportArea;
    private RoadNetwork roadNetwork;
    private Map<String, Point2D> junctions = new HashMap<>();
    private List<Road> roads = new ArrayList<>();
    private String cityName = "";
    private List<String> bottlenecks = new ArrayList<>();
    private String sourceName = "";
    private String sinkName = "";

    public CompactRoadOptimizer() {
        setTitle("Road Capacity Optimizer");
        setSize(1000, 700);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        // Create UI components
        createMenu();
        createMapPanel();
        createControlPanel();
        createReportPanel();

        setVisible(true);
    }

    private void createMenu() {
        JMenuBar menuBar = new JMenuBar();
        JMenu fileMenu = new JMenu("File");
        JMenuItem loadItem = new JMenuItem("Load Map");
        JMenuItem exitItem = new JMenuItem("Exit");

        loadItem.addActionListener(e -> loadMap());
        exitItem.addActionListener(e -> System.exit(0));

        fileMenu.add(loadItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);
        menuBar.add(fileMenu);

        JMenu analysisMenu = new JMenu("Analysis");
        JMenuItem runItem = new JMenuItem("Run Analysis");
        runItem.addActionListener(e -> runAnalysis());
        analysisMenu.add(runItem);
        menuBar.add(analysisMenu);

        setJMenuBar(menuBar);
    }

    private void createMapPanel() {
        mapPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (roadNetwork != null) {
                    drawRoadNetwork((Graphics2D) g);
                }
            }
        };

        mapPanel.setBackground(Color.WHITE);
        mapPanel.setPreferredSize(new Dimension(600, getHeight())); // Reduce width to 600px

        add(mapPanel, BorderLayout.CENTER);
    }




    private void createControlPanel() {
        JPanel controlPanel = new JPanel(new FlowLayout());
        JButton loadButton = new JButton("Load Map");
        JButton analyzeButton = new JButton("Analyze");
        JButton upgradePathButton = new JButton("Find Upgrade Path");

        loadButton.addActionListener(e -> loadMap());
        analyzeButton.addActionListener(e -> runAnalysis());
        upgradePathButton.addActionListener(e -> findUpgradePath());

        controlPanel.add(loadButton);
        controlPanel.add(analyzeButton);
        controlPanel.add(upgradePathButton);
        add(controlPanel, BorderLayout.NORTH);
    }

    private void createReportPanel() {
        reportArea = new JTextArea();
        reportArea.setEditable(false);
        reportArea.setFont(new Font("Monospaced", Font.PLAIN, 14)); // Increase font size

        JScrollPane scrollPane = new JScrollPane(reportArea);
        scrollPane.setPreferredSize(new Dimension(500, 700)); // Expand width to 500px
        add(scrollPane, BorderLayout.EAST);
    }



    private void loadMap() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select Map File");
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            try {
                loadMapFromFile(fileChooser.getSelectedFile());
                mapPanel.repaint();
                reportArea.setText("Map loaded: " + cityName);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "Error loading map: " + ex.getMessage());
            }
        }
    }

    private void loadMapFromFile(File file) throws IOException {
        junctions.clear();
        roads.clear();

        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line = reader.readLine();
            cityName = line.trim();

            // Read junctions
            while ((line = reader.readLine()) != null && !line.trim().equals("ROADS")) {
                if (line.trim().isEmpty()) continue;

                String[] parts = line.split(",");
                if (parts.length >= 3) {
                    junctions.put(parts[0].trim(),
                            new Point2D.Double(Double.parseDouble(parts[1].trim()),
                                    Double.parseDouble(parts[2].trim())));
                }
            }

            // Read roads
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;

                String[] parts = line.split(",");
                if (parts.length >= 4) {
                    int traffic = parts.length > 4 ? Integer.parseInt(parts[4].trim()) : 0;
                    roads.add(new Road(parts[0].trim(), parts[1].trim(), parts[2].trim(),
                            Integer.parseInt(parts[3].trim()), traffic));
                }
            }
        }

        buildRoadNetwork();
    }

    private void buildRoadNetwork() {
        roadNetwork = new RoadNetwork();

        for (String junction : junctions.keySet()) {
            roadNetwork.addVertex(junction);
        }

        for (Road road : roads) {
            roadNetwork.addEdge(road.from, road.to, road.capacity, road.traffic);
        }
    }

    private void drawLegend(Graphics2D g2d) {
        int legendX = mapPanel.getWidth() - 180;
        int legendY = 20;

        g2d.setColor(Color.BLACK);
        g2d.drawRect(legendX, legendY, 160, 100); // Legend box
        g2d.drawString("Traffic Levels:", legendX + 10, legendY + 15);

        g2d.setColor(Color.GREEN);
        g2d.fillRect(legendX + 10, legendY + 30, 15, 15);
        g2d.setColor(Color.BLACK);
        g2d.drawString("Low (<50%)", legendX + 30, legendY + 43);

        g2d.setColor(Color.ORANGE);
        g2d.fillRect(legendX + 10, legendY + 50, 15, 15);
        g2d.setColor(Color.BLACK);
        g2d.drawString("Medium (50-80%)", legendX + 30, legendY + 63);

        g2d.setColor(Color.RED);
        g2d.fillRect(legendX + 10, legendY + 70, 15, 15);
        g2d.setColor(Color.BLACK);
        g2d.drawString("High (>80%)", legendX + 30, legendY + 83);
    }

    private void drawRoadNetwork(Graphics2D g2d) {
        g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double scale = calculateScale();

        // Draw roads
        for (Road road : roads) {
            Point2D from = junctions.get(road.from);
            Point2D to = junctions.get(road.to);

            if (from != null && to != null) {
                int x1 = (int) (from.getX() * scale) + 20;
                int y1 = (int) (from.getY() * scale) + 20;
                int x2 = (int) (to.getX() * scale) + 20;
                int y2 = (int) (to.getY() * scale) + 20;

                // Color based on traffic/capacity ratio
                float ratio = road.traffic / (float) road.capacity;
                Color roadColor;

                if (bottlenecks.contains(road.from + "-" + road.to) || bottlenecks.contains(road.to + "-" + road.from)) {
                    roadColor = Color.RED;
                    g2d.setStroke(new BasicStroke(3));
                } else if (ratio < 0.5) {
                    roadColor = Color.GREEN;
                    g2d.setStroke(new BasicStroke(1));
                } else if (ratio < 0.8) {
                    roadColor = Color.ORANGE;
                    g2d.setStroke(new BasicStroke(2));
                } else {
                    roadColor = Color.RED;
                    g2d.setStroke(new BasicStroke(2));
                }

                g2d.setColor(roadColor);
                g2d.draw(new Line2D.Double(x1, y1, x2, y2));

                // Rotate and draw road name along the road direction
                drawRotatedRoadLabel(g2d, road.id, x1, y1, x2, y2);
            }
        }

        // Draw junctions
        for (Map.Entry<String, Point2D> entry : junctions.entrySet()) {
            int x = (int) (entry.getValue().getX() * scale) + 20;
            int y = (int) (entry.getValue().getY() * scale) + 20;

            // Junction color coding
            if (entry.getKey().equals(sourceName)) {
                g2d.setColor(Color.BLUE);
                g2d.fillOval(x - 8, y - 8, 16, 16);
            } else if (entry.getKey().equals(sinkName)) {
                g2d.setColor(Color.GREEN);
                g2d.fillOval(x - 8, y - 8, 16, 16);
            } else {
                g2d.setColor(Color.GRAY);
                g2d.fillOval(x - 5, y - 5, 10, 10);
            }

            // Draw junction name
            g2d.setColor(Color.BLACK);
            g2d.drawString(entry.getKey(), x + 5, y - 5);
        }

        drawLegend(g2d); // Ensure legend remains
    }

    private void drawRotatedRoadLabel(Graphics2D g2d, String text, int x1, int y1, int x2, int y2) {
        double angle = Math.atan2(y2 - y1, x2 - x1); // Angle of the road in radians

        // Ensure the label is within ±90° for easy reading
        if (angle < -Math.PI / 2 || angle > Math.PI / 2) {
            angle += Math.PI; // Flip text to keep it readable
        }

        int midX = (x1 + x2) / 2;
        int midY = (y1 + y2) / 2;

        // Save original transform
        AffineTransform oldTransform = g2d.getTransform();

        // Apply rotation
        g2d.translate(midX, midY);
        g2d.rotate(angle);

        // Draw text with a smaller font
        g2d.setFont(new Font("SansSerif", Font.PLAIN, 10));
        g2d.setColor(Color.BLACK);
        g2d.drawString(text, -g2d.getFontMetrics().stringWidth(text) / 2, -3);

        // Restore original transform
        g2d.setTransform(oldTransform);
    }


    private double calculateScale() {
        double maxX = 1, maxY = 1;
        for (Point2D point : junctions.values()) {
            maxX = Math.max(maxX, point.getX());
            maxY = Math.max(maxY, point.getY());
        }

        double scaleX = (mapPanel.getWidth() - 40) / maxX;
        double scaleY = (mapPanel.getHeight() - 40) / maxY;
        return Math.min(scaleX, scaleY);
    }

    private void runAnalysis() {
        if (roadNetwork == null) {
            JOptionPane.showMessageDialog(this, "Please load a map first.");
            return;
        }

        try {
            setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));

            // Get source and sink
            sourceName = promptForJunction("Select source junction (entry point)");
            if (sourceName == null) return;

            sinkName = promptForJunction("Select sink junction (exit point)");
            if (sinkName == null) return;

            // Run max flow algorithm
            DinicMaxFlow maxFlow = new DinicMaxFlow(roadNetwork);
            int flow = maxFlow.findMaxFlow(sourceName, sinkName);

            // Get bottlenecks
            bottlenecks = maxFlow.findCriticalBottlenecks(sourceName, sinkName);
            Map<String, Double> utilization = maxFlow.getRoadUtilization();
            Map<String, Integer> flowValues = maxFlow.getFlowValues();

            // Generate report
            StringBuilder report = new StringBuilder();
            report.append("ROAD CAPACITY ANALYSIS\n");
            report.append("=====================\n");
            report.append("City: ").append(cityName).append("\n");
            report.append("Source: ").append(sourceName).append("\n");
            report.append("Sink: ").append(sinkName).append("\n");
            report.append("Maximum Flow: ").append(flow).append(" vehicles/hour\n\n");

            report.append("CRITICAL BOTTLENECKS:\n");
            for (String bottleneck : bottlenecks) {
                String[] parts = bottleneck.split("-");
                Road road = findRoad(parts[0], parts[1]);
                if (road != null) {
                    report.append("• Road ").append(road.id)
                            .append(" (").append(parts[0]).append(" → ").append(parts[1]).append(")\n");
                    report.append("  Current capacity: ").append(road.capacity).append(" vehicles/hour\n");

                    int currentFlow = flowValues.getOrDefault(bottleneck, 0);
                    report.append("  Current flow: ").append(currentFlow).append(" vehicles/hour\n");
                    report.append("  Utilization: ").append(String.format("%.1f%%", utilization.get(bottleneck) * 100)).append("\n");

                    // Calculate recommended capacity based on network analysis
                    int additionalCapacityNeeded = maxFlow.calculateRequiredCapacityIncrease(bottleneck);
                    int recommendedCapacity = road.capacity + additionalCapacityNeeded;
                    report.append("  Recommended capacity: ").append(recommendedCapacity).append(" vehicles/hour\n");
                    report.append("  Required increase: ").append(additionalCapacityNeeded).append(" vehicles/hour\n\n");
                }
            }

            reportArea.setText(report.toString());
            mapPanel.repaint();

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error during analysis: " + ex.getMessage());
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    private void findUpgradePath() {
        if (roadNetwork == null || bottlenecks.isEmpty()) {
            JOptionPane.showMessageDialog(this, "Please run analysis first.");
            return;
        }

        // Get priorities based on min-cut analysis
        DinicMaxFlow maxFlow = new DinicMaxFlow(roadNetwork);
        maxFlow.findMaxFlow(sourceName, sinkName);
        Map<String, Integer> upgradePriority = maxFlow.getPriorityRanking(bottlenecks);

        StringBuilder report = new StringBuilder(reportArea.getText());
        report.append("\nRECOMMENDED UPGRADE PATH:\n");

        // Sort roads by priority
        List<Map.Entry<String, Integer>> sortedRoads = new ArrayList<>(upgradePriority.entrySet());
        sortedRoads.sort(Map.Entry.<String, Integer>comparingByValue().reversed());

        // Report top roads to upgrade
        int count = 0;
        for (Map.Entry<String, Integer> entry : sortedRoads) {
            if (count++ >= 5) break;

            String[] parts = entry.getKey().split("-");
            Road road = findRoad(parts[0], parts[1]);
            if (road != null) {
                report.append(count).append(". Upgrade road ").append(road.id)
                        .append(" (").append(parts[0]).append(" → ").append(parts[1]).append(")\n");
                report.append("   Priority score: ").append(entry.getValue()).append("\n");

                int currentFlow = maxFlow.getFlowValues().getOrDefault(entry.getKey(), 0);
                report.append("   Current capacity: ").append(road.capacity).append(" vehicles/hour\n");
                report.append("   Current flow: ").append(currentFlow).append(" vehicles/hour\n");

                int additionalCapacityNeeded = maxFlow.calculateRequiredCapacityIncrease(entry.getKey());
                int recommendedCapacity = road.capacity + additionalCapacityNeeded;
                report.append("   Recommended capacity: ").append(recommendedCapacity).append(" vehicles/hour\n");

                int estimatedCost = additionalCapacityNeeded * 10000;
                report.append("   Estimated upgrade cost: ₹").append(estimatedCost).append("\n\n");
            }
        }

        reportArea.setText(report.toString());
    }

    private String promptForJunction(String message) {
        String[] junctionIds = junctions.keySet().toArray(new String[0]);
        return (String) JOptionPane.showInputDialog(this, message, "Select Junction",
                JOptionPane.QUESTION_MESSAGE, null, junctionIds, junctionIds[0]);
    }

    private Road findRoad(String from, String to) {
        for (Road road : roads) {
            if ((road.from.equals(from) && road.to.equals(to)) ||
                    (road.from.equals(to) && road.to.equals(from))) {
                return road;
            }
        }
        return null;
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(CompactRoadOptimizer::new);
    }

    // Simple Road class
    static class Road {
        String id, from, to;
        int capacity, traffic;

        Road(String id, String from, String to, int capacity, int traffic) {
            this.id = id;
            this.from = from;
            this.to = to;
            this.capacity = capacity;
            this.traffic = traffic;
        }
    }

    // Road Network class
    static class RoadNetwork {
        private Map<String, Map<String, Integer>> capacityGraph = new HashMap<>();
        private Map<String, Map<String, Integer>> trafficGraph = new HashMap<>();

        void addVertex(String v) {
            capacityGraph.putIfAbsent(v, new HashMap<>());
            trafficGraph.putIfAbsent(v, new HashMap<>());
        }

        void addEdge(String from, String to, int capacity, int traffic) {
            addVertex(from);
            addVertex(to);
            capacityGraph.get(from).put(to, capacity);
            capacityGraph.get(to).put(from, capacity);
            trafficGraph.get(from).put(to, traffic);
            trafficGraph.get(to).put(from, traffic);
        }

        Set<String> getVertices() {
            return capacityGraph.keySet();
        }

        Map<String, Integer> getNeighbors(String v) {
            return capacityGraph.getOrDefault(v, Collections.emptyMap());
        }

        int getCapacity(String from, String to) {
            return capacityGraph.getOrDefault(from, Collections.emptyMap()).getOrDefault(to, 0);
        }
    }

    // Improved Max Flow implementation
    static class DinicMaxFlow {
        private RoadNetwork network;
        private Map<String, Map<String, Integer>> residual = new HashMap<>();
        private Map<String, Integer> level;
        private Map<String, Iterator<String>> edges;
        private Map<String, Double> utilization = new HashMap<>();
        private Map<String, Map<String, Integer>> flow = new HashMap<>();
        private Set<String> minCutEdges = new HashSet<>();

        DinicMaxFlow(RoadNetwork network) {
            this.network = network;

            for (String v : network.getVertices()) {
                residual.put(v, new HashMap<>());
                flow.put(v, new HashMap<>());

                for (Map.Entry<String, Integer> e : network.getNeighbors(v).entrySet()) {
                    residual.get(v).put(e.getKey(), e.getValue());
                    flow.get(v).put(e.getKey(), 0);
                }
            }
        }

        int findMaxFlow(String source, String sink) {
            int maxFlow = 0;

            while (bfs(source, sink)) {
                edges = new HashMap<>();
                for (String v : network.getVertices()) {
                    edges.put(v, new ArrayList<>(residual.get(v).keySet()).iterator());
                }

                int pathFlow;
                while ((pathFlow = dfs(source, sink, Integer.MAX_VALUE)) > 0) {
                    maxFlow += pathFlow;
                }
            }

            // Find min-cut edges after max flow calculation
            findMinCut(source, sink);
            calculateUtilization();
            return maxFlow;
        }

        // Find the min-cut in the residual graph
        private void findMinCut(String source, String sink) {
            // Vertices reachable from source in residual graph
            Set<String> sourceReachable = new HashSet<>();
            Queue<String> queue = new LinkedList<>();
            queue.add(source);
            sourceReachable.add(source);

            while (!queue.isEmpty()) {
                String current = queue.poll();
                for (Map.Entry<String, Integer> edge : residual.get(current).entrySet()) {
                    String next = edge.getKey();
                    int capacity = edge.getValue();

                    if (capacity > 0 && !sourceReachable.contains(next)) {
                        sourceReachable.add(next);
                        queue.add(next);
                    }
                }
            }

            // Identify min-cut edges
            minCutEdges.clear();
            for (String u : network.getVertices()) {
                if (!sourceReachable.contains(u)) continue;

                for (String v : network.getVertices()) {
                    if (sourceReachable.contains(v)) continue;

                    // Check if there was a flow from u to v
                    if (flow.get(u).getOrDefault(v, 0) > 0) {
                        minCutEdges.add(u + "-" + v);
                    }
                }
            }
        }

        private boolean bfs(String source, String sink) {
            level = new HashMap<>();

            for (String v : network.getVertices()) {
                level.put(v, -1);
            }

            level.put(source, 0);

            Queue<String> queue = new LinkedList<>();
            queue.add(source);

            while (!queue.isEmpty()) {
                String u = queue.poll();

                for (Map.Entry<String, Integer> edge : residual.get(u).entrySet()) {
                    String v = edge.getKey();
                    int cap = edge.getValue();

                    if (level.get(v) < 0 && cap > 0) {
                        level.put(v, level.get(u) + 1);
                        queue.add(v);
                    }
                }
            }

            return level.get(sink) >= 0;
        }

        private int dfs(String u, String sink, int flow) {
            if (u.equals(sink)) return flow;

            while (edges.get(u).hasNext()) {
                String v = edges.get(u).next();

                if (residual.get(u).getOrDefault(v, 0) > 0 && level.get(v) == level.get(u) + 1) {
                    int currFlow = Math.min(flow, residual.get(u).get(v));
                    int tmpFlow = dfs(v, sink, currFlow);

                    if (tmpFlow > 0) {
                        residual.get(u).put(v, residual.get(u).get(v) - tmpFlow);
                        residual.get(v).put(u, residual.get(v).getOrDefault(u, 0) + tmpFlow);

                        if (network.getNeighbors(u).containsKey(v)) {
                            this.flow.get(u).put(v, this.flow.get(u).getOrDefault(v, 0) + tmpFlow);
                        }

                        return tmpFlow;
                    }
                }
            }

            return 0;
        }

        private void calculateUtilization() {
            for (String from : network.getVertices()) {
                for (Map.Entry<String, Integer> edge : network.getNeighbors(from).entrySet()) {
                    String to = edge.getKey();
                    int capacity = edge.getValue();
                    int flowAmount = this.flow.get(from).getOrDefault(to, 0);

                    String roadKey = from + "-" + to;
                    if (capacity > 0) {
                        utilization.put(roadKey, (double)flowAmount / capacity);
                    } else {
                        utilization.put(roadKey, 0.0);
                    }
                }
            }
        }

        // Get all flow values for reporting
        Map<String, Integer> getFlowValues() {
            Map<String, Integer> flowValues = new HashMap<>();
            for (String from : network.getVertices()) {
                for (String to : flow.get(from).keySet()) {
                    int flowAmount = flow.get(from).get(to);
                    if (flowAmount > 0) {
                        flowValues.put(from + "-" + to, flowAmount);
                    }
                }
            }
            return flowValues;
        }

        // Find critical bottlenecks based on min-cut analysis
        List<String> findCriticalBottlenecks(String source, String sink) {
            List<String> criticalBottlenecks = new ArrayList<>(minCutEdges);

            // Sort by utilization (most utilized first)
            criticalBottlenecks.sort((a, b) -> {
                return Double.compare(utilization.getOrDefault(b, 0.0),
                        utilization.getOrDefault(a, 0.0));
            });

            return criticalBottlenecks;
        }

        // Calculate required capacity increase for a road
        int calculateRequiredCapacityIncrease(String roadKey) {
            if (!minCutEdges.contains(roadKey)) {
                return 0; // Not a bottleneck, no increase needed
            }

            String[] parts = roadKey.split("-");
            String from = parts[0];
            String to = parts[1];

            int currentCapacity = network.getCapacity(from, to);
            int currentFlow = flow.get(from).getOrDefault(to, 0);

            // If the road is part of a min-cut and at capacity,
            // calculate a reasonable increase to improve overall network flow
            if (currentFlow == currentCapacity) {
                // For demonstration, return 20% of total max flow
                // In a real system, this would be more sophisticated
                int totalFlow = 0;
                for (String outNeighbor : flow.get(from).keySet()) {
                    totalFlow += flow.get(from).get(outNeighbor);
                }

                return Math.max(100, totalFlow / 5); // At least 100 or 20% of total flow
            }

            return 0;
        }

        // Calculate priority ranking for bottlenecks
        Map<String, Integer> getPriorityRanking(List<String> bottlenecks) {
            Map<String, Integer> priorities = new HashMap<>();

            // Give the highest priority to min-cut edges
            for (String bottleneck : bottlenecks) {
                if (minCutEdges.contains(bottleneck)) {
                    String[] parts = bottleneck.split("-");
                    String from = parts[0];
                    String to = parts[1];

                    int currentFlow = flow.get(from).getOrDefault(to, 0);
                    int currentCapacity = network.getCapacity(from, to);

                    // Priority is higher for roads with higher flow and higher utilization
                    int priority = (int)(currentFlow * (currentFlow / (double)currentCapacity));
                    priorities.put(bottleneck, priority);
                } else {
                    priorities.put(bottleneck, 0); // Not a critical bottleneck
                }
            }

            return priorities;
        }

        Map<String, Double> getRoadUtilization() {
            return utilization;
        }
    }
}
