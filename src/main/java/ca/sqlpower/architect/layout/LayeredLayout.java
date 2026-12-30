/*
 * Copyright (c) 2008, SQL Power Group Inc.
 *
 * This file is part of Power*Architect.
 *
 * Power*Architect is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * Power*Architect is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>. 
 */
package ca.sqlpower.architect.layout;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import ca.sqlpower.architect.swingui.BasicRelationshipUI;
import ca.sqlpower.architect.swingui.Relationship;
import ca.sqlpower.architect.swingui.RelationshipUI;
import ca.sqlpower.architect.swingui.TablePane;

/**
 * Arranges the tables in columns that read from left to right: every parent
 * table is on the left of its children, so the relationships all flow in the
 * same direction.
 * <p>
 * This is the classic layered approach: break cycles, assign a column to each
 * table, order the tables of each column to get as few crossings as possible,
 * align each table with the ones it is related to, and finally route the
 * lines. The lines that leave the same parent share a trunk, and different
 * parents never share one. Groups of tables that are not related to each other
 * are placed side by side, and the tables without relationships go last.
 */
public class LayeredLayout extends AbstractLayout {

    private static final int MARGIN = 40;
    /** Vertical distance between two tables of the same column. */
    private static final int TABLE_GAP = 36;
    /** Room kept for a line that passes between two tables. */
    private static final int LINE_GAP = 16;
    private static final int GROUP_GAP = 80;
    /** Distance between a table and the nearest vertical line. */
    private static final int TRUNK_MARGIN = 42;
    private static final int TRACK_GAP = 12;
    private static final int MIN_COLUMN_GAP = 96;
    private static final int PORT_GAP = 16;
    private static final int PORT_MARGIN = 12;
    private static final int SELF_REFERENCE_ROOM = 45;
    private static final int FRAMES = 12;

    /** A table, or the place where a long line crosses a column. */
    private static class Node {
        final LayoutNode real;
        /** Height of the table; <code>height</code> also counts its notes. */
        int tableHeight;
        int width;
        int height;
        int group = -1;
        int layer;
        int order;
        double key;
        double top;
        int x;
        int y;
        /** Edges of the original graph. */
        final List<Edge> out = new ArrayList<Edge>();
        final List<Edge> in = new ArrayList<Edge>();
        /** Neighbours in the previous and in the next column. */
        final List<Node> previous = new ArrayList<Node>();
        final List<Node> next = new ArrayList<Node>();

        Node(LayoutNode real) {
            this.real = real;
        }

        double centre() {
            return top + tableHeight / 2.0;
        }
    }

    /** A relationship. After breaking the cycles, it always goes from left to right. */
    private static class Edge {
        final LayoutEdge real;
        final Node parent;
        final Node child;
        Node left;
        Node right;
        Port leftPort;
        Port rightPort;
        /** The line bends between this column and the next one. */
        int gap;
        int bendX;

        Edge(LayoutEdge real, Node parent, Node child) {
            this.real = real;
            this.parent = parent;
            this.child = child;
            this.left = parent;
            this.right = child;
        }
    }

    /** The place of a table's border where one or more lines arrive. */
    private static class Port {
        final Node node;
        final boolean onRight;
        final List<Edge> edges = new ArrayList<Edge>();
        double y;
        double wanted;

        Port(Node node, boolean onRight) {
            this.node = node;
            this.onRight = onRight;
        }

        double oppositeY(Edge e) {
            return onRight ? e.rightPort.y : e.leftPort.y;
        }
    }

    /** The vertical line shared by the relationships of a parent in a gap. */
    private static class Trunk {
        final List<Edge> edges = new ArrayList<Edge>();
        final TreeSet<Integer> lefts = new TreeSet<Integer>();
        final TreeSet<Integer> rights = new TreeSet<Integer>();
        int min;
        int max;
        int track;

        void measure() {
            min = Math.min(lefts.first(), rights.first());
            max = Math.max(lefts.last(), rights.last());
        }
    }

    private final List<Node> nodes = new ArrayList<Node>();
    private final List<Edge> edges = new ArrayList<Edge>();
    private Point[] starts = new Point[0];
    private int frameNumber;

    @Override
    public void setup(Collection<? extends LayoutNode> layoutNodes, Collection<? extends LayoutEdge> layoutEdges,
            Rectangle rect) {
        super.setup(layoutNodes, layoutEdges, rect);
        nodes.clear();
        edges.clear();
        frameNumber = 0;

        Map<LayoutNode, Node> byTable = new IdentityHashMap<LayoutNode, Node>();
        for (LayoutNode n : layoutNodes) {
            if (byTable.containsKey(n)) continue;
            Node node = new Node(n);
            node.tableHeight = Math.max(1, n.getHeight());
            node.height = node.tableHeight;
            node.width = Math.max(1, n.getWidth());
            if (n instanceof TablePane) {
                Rectangle notes = ((TablePane) n).getStackedNotesBounds();
                if (notes != null) {
                    node.height = Math.max(node.height, notes.y + notes.height);
                    node.width = Math.max(node.width, notes.x + notes.width);
                }
            }
            byTable.put(n, node);
            nodes.add(node);
        }
        for (LayoutEdge e : layoutEdges) {
            Node parent = byTable.get(e.getTailNode());
            Node child = byTable.get(e.getHeadNode());
            if (parent == null || child == null) continue;
            if (parent == child) {
                parent.height = Math.max(parent.height, parent.tableHeight + SELF_REFERENCE_ROOM);
                continue;
            }
            Edge edge = new Edge(e, parent, child);
            edges.add(edge);
            parent.out.add(edge);
            child.in.add(edge);
        }

        starts = new Point[nodes.size()];
        for (int i = 0; i < starts.length; i++) {
            starts[i] = new Point(nodes.get(i).real.getX(), nodes.get(i).real.getY());
        }
        arrange();
    }

    // ------------------------------- animation -------------------------------

    public boolean isDone() {
        return frameNumber >= FRAMES;
    }

    public void nextFrame() {
        frameNumber++;
        if (isDone()) {
            done();
            return;
        }
        double t = (double) frameNumber / FRAMES;
        t = t * t * (3 - 2 * t);
        for (int i = 0; i < starts.length; i++) {
            Node n = nodes.get(i);
            n.real.setLocation((int) Math.round(starts[i].x + (n.x - starts[i].x) * t),
                    (int) Math.round(starts[i].y + (n.y - starts[i].y) * t));
        }
    }

    /** Puts everything in its final place. */
    public void done() {
        frameNumber = FRAMES;
        for (Node n : nodes) {
            if (n.real.getX() != n.x || n.real.getY() != n.y) {
                n.real.setLocation(n.x, n.y);
            }
            if (n.real instanceof TablePane) {
                ((TablePane) n.real).stackNotes();
            }
        }
        for (Edge e : edges) {
            if (e.real instanceof Relationship) {
                route(e, (Relationship) e.real);
            }
        }
    }

    private void route(Edge e, Relationship r) {
        boolean leftToRight = e.parent == e.left;
        Port parentPort = leftToRight ? e.leftPort : e.rightPort;
        Port childPort = leftToRight ? e.rightPort : e.leftPort;
        r.setOrientation(leftToRight
                ? RelationshipUI.PARENT_FACES_RIGHT | RelationshipUI.CHILD_FACES_LEFT
                : RelationshipUI.PARENT_FACES_LEFT | RelationshipUI.CHILD_FACES_RIGHT);

        int ending = ((BasicRelationshipUI) r.getUI()).getTerminationLength();
        double from = leftToRight ? e.parent.x + e.parent.real.getWidth() + ending : e.parent.x - ending;
        double to = leftToRight ? e.child.x - ending : e.child.x + e.child.real.getWidth() + ending;
        r.setBend(from == to ? 0.5 : (e.bendX - from) / (to - from));

        r.setPkConnection(fraction(parentPort));
        r.setFkConnection(fraction(childPort));
        r.revalidate();
    }

    /** Half a pixel more, because the fraction is truncated when it is used. */
    private static double fraction(Port p) {
        return ((int) Math.round(p.y) + 0.5) / p.node.tableHeight;
    }

    // ----------------------- groups of related tables ------------------------

    private void arrange() {
        List<List<Node>> groups = new ArrayList<List<Node>>();
        List<Node> alone = new ArrayList<Node>();
        for (Node n : nodes) {
            if (n.group >= 0) continue;
            if (n.in.isEmpty() && n.out.isEmpty()) {
                alone.add(n);
                continue;
            }
            List<Node> group = new ArrayList<Node>();
            n.group = groups.size();
            group.add(n);
            for (int i = 0; i < group.size(); i++) {
                for (Edge e : group.get(i).out) addToGroup(group, e.child, n.group);
                for (Edge e : group.get(i).in) addToGroup(group, e.parent, n.group);
            }
            groups.add(group);
        }

        final Map<List<Node>, Rectangle> sizes = new IdentityHashMap<List<Node>, Rectangle>();
        double area = 0;
        int widest = 0;
        for (List<Node> group : groups) {
            Rectangle size = arrangeGroup(group);
            sizes.put(group, size);
            area += (double) (size.width + GROUP_GAP) * (size.height + GROUP_GAP);
            widest = Math.max(widest, size.width);
        }
        for (Node n : alone) {
            area += (double) (n.width + GROUP_GAP) * (n.height + TABLE_GAP);
            widest = Math.max(widest, n.width);
        }
        int pageWidth = Math.max(widest, (int) Math.sqrt(area * 1.6));

        // the biggest group first, and then in rows by height
        Collections.sort(groups, new Comparator<List<Node>>() {
            public int compare(List<Node> a, List<Node> b) {
                return Integer.compare(sizes.get(b).height, sizes.get(a).height);
            }
        });
        int left = frame.x + MARGIN;
        int x = left;
        int y = frame.y + MARGIN;
        int rowHeight = 0;
        for (List<Node> group : groups) {
            Rectangle size = sizes.get(group);
            if (x > left && x + size.width > left + pageWidth) {
                x = left;
                y += rowHeight + GROUP_GAP;
                rowHeight = 0;
            }
            for (Node n : group) {
                n.x += x;
                n.y += y;
                for (Edge e : n.out) e.bendX += x;
            }
            x += size.width + GROUP_GAP;
            rowHeight = Math.max(rowHeight, size.height);
        }
        if (!alone.isEmpty()) {
            arrangeGrid(alone, left, groups.isEmpty() ? y : y + rowHeight + GROUP_GAP, pageWidth);
        }
    }

    private static void addToGroup(List<Node> group, Node n, int number) {
        if (n.group >= 0) return;
        n.group = number;
        group.add(n);
    }

    private static void arrangeGrid(List<Node> tables, int left, int top, int pageWidth) {
        Collections.sort(tables, new Comparator<Node>() {
            public int compare(Node a, Node b) {
                return String.valueOf(a.real.getNodeName()).compareToIgnoreCase(String.valueOf(b.real.getNodeName()));
            }
        });
        int columns = tables.size();
        int[] widths;
        while (true) {
            widths = new int[columns];
            for (int i = 0; i < tables.size(); i++) {
                widths[i % columns] = Math.max(widths[i % columns], tables.get(i).width);
            }
            int total = (columns - 1) * TABLE_GAP;
            for (int w : widths) total += w;
            if (total <= pageWidth || columns == 1) break;
            columns--;
        }
        int y = top;
        for (int i = 0; i < tables.size(); i += columns) {
            int x = left;
            int rowHeight = 0;
            for (int c = 0; c < columns && i + c < tables.size(); c++) {
                Node n = tables.get(i + c);
                n.x = x;
                n.y = y;
                x += widths[c] + TABLE_GAP;
                rowHeight = Math.max(rowHeight, n.height);
            }
            y += rowHeight + TABLE_GAP;
        }
    }

    // ------------------------------- one group -------------------------------

    /** Arranges the group with its top left corner at (0,0) and returns its size. */
    private static Rectangle arrangeGroup(List<Node> group) {
        List<Edge> groupEdges = new ArrayList<Edge>();
        for (Node n : group) groupEdges.addAll(n.out);

        breakCycles(group);
        assignLayers(group, groupEdges);
        List<List<Node>> layers = order(group, groupEdges);
        if (splitTallLayers(layers)) {
            layers = order(group, groupEdges);
        }
        alignVertically(layers);
        placePorts(group, groupEdges);
        chooseGaps(layers, group, groupEdges);
        return placeColumns(layers, groupEdges);
    }

    private static void breakCycles(List<Node> group) {
        List<Node> roots = new ArrayList<Node>(group);
        Collections.sort(roots, new Comparator<Node>() {
            public int compare(Node a, Node b) {
                if (a.in.isEmpty() != b.in.isEmpty()) return a.in.isEmpty() ? -1 : 1;
                return Integer.compare(b.out.size() - b.in.size(), a.out.size() - a.in.size());
            }
        });
        Map<Node, Integer> next = new IdentityHashMap<Node, Integer>();
        Map<Node, Boolean> open = new IdentityHashMap<Node, Boolean>();
        for (Node root : roots) {
            if (next.containsKey(root)) continue;
            List<Node> stack = new ArrayList<Node>();
            stack.add(root);
            next.put(root, 0);
            open.put(root, true);
            while (!stack.isEmpty()) {
                Node n = stack.get(stack.size() - 1);
                int i = next.get(n);
                if (i == n.out.size()) {
                    open.remove(n);
                    stack.remove(stack.size() - 1);
                    continue;
                }
                next.put(n, i + 1);
                Edge e = n.out.get(i);
                if (open.containsKey(e.child)) {
                    e.left = e.child;
                    e.right = e.parent;
                } else if (!next.containsKey(e.child)) {
                    next.put(e.child, 0);
                    open.put(e.child, true);
                    stack.add(e.child);
                }
            }
        }
    }

    private static void assignLayers(List<Node> group, List<Edge> groupEdges) {
        Map<Node, List<Edge>> outs = new IdentityHashMap<Node, List<Edge>>();
        Map<Node, int[]> ins = new IdentityHashMap<Node, int[]>();
        for (Node n : group) {
            n.layer = 0;
            outs.put(n, new ArrayList<Edge>());
            ins.put(n, new int[2]);
        }
        for (Edge e : groupEdges) {
            outs.get(e.left).add(e);
            ins.get(e.right)[0]++;
            ins.get(e.right)[1]++;
        }
        List<Node> sorted = new ArrayList<Node>();
        for (Node n : group) {
            if (ins.get(n)[0] == 0) sorted.add(n);
        }
        for (int i = 0; i < sorted.size(); i++) {
            Node n = sorted.get(i);
            for (Edge e : outs.get(n)) {
                e.right.layer = Math.max(e.right.layer, n.layer + 1);
                if (--ins.get(e.right)[0] == 0) sorted.add(e.right);
            }
        }
        // shorten the lines: catalogues go right next to the tables that use them
        int first = Integer.MAX_VALUE;
        for (int i = sorted.size() - 1; i >= 0; i--) {
            Node n = sorted.get(i);
            int limit = Integer.MAX_VALUE;
            for (Edge e : outs.get(n)) limit = Math.min(limit, e.right.layer - 1);
            if (limit != Integer.MAX_VALUE && outs.get(n).size() > ins.get(n)[1]) n.layer = limit;
            first = Math.min(first, n.layer);
        }
        for (Node n : group) n.layer -= first;
    }

    /**
     * Spreads the tables of the columns that are too tall over several columns.
     */
    private static boolean splitTallLayers(List<List<Node>> layers) {
        double area = 0;
        int tallest = 0;
        for (List<Node> layer : layers) {
            for (Node n : layer) {
                if (n.real == null) continue;
                area += (n.width + MIN_COLUMN_GAP) * (double) (n.height + TABLE_GAP);
                tallest = Math.max(tallest, n.height);
            }
        }
        double limit = Math.max(Math.max(600, tallest * 1.5), Math.sqrt(area / 1.4));
        boolean split = false;
        int shift = 0;
        for (List<Node> layer : layers) {
            List<Node> tables = new ArrayList<Node>();
            double total = 0;
            for (Node n : layer) {
                if (n.real == null) continue;
                tables.add(n);
                total += n.height + TABLE_GAP;
            }
            int parts = total > limit * 1.3 ? (int) Math.ceil(total / limit) : 1;
            parts = Math.min(parts, Math.max(1, tables.size() / 2));
            for (int i = 0; i < tables.size(); i++) {
                tables.get(i).layer += shift + i % parts;
            }
            shift += parts - 1;
            split |= parts > 1;
        }
        return split;
    }

    // -------------------------- order in the columns -------------------------

    private static List<List<Node>> order(List<Node> group, List<Edge> groupEdges) {
        int count = 0;
        for (Node n : group) {
            count = Math.max(count, n.layer + 1);
            n.previous.clear();
            n.next.clear();
        }
        List<List<Node>> layers = new ArrayList<List<Node>>();
        for (int i = 0; i < count; i++) layers.add(new ArrayList<Node>());
        // the group was collected going from neighbour to neighbour, which is a good start
        for (Node n : group) layers.get(n.layer).add(n);
        for (Edge e : groupEdges) {
            Node last = e.left;
            for (int l = e.left.layer + 1; l < e.right.layer; l++) {
                Node pass = new Node(null);
                pass.layer = l;
                layers.get(l).add(pass);
                link(last, pass);
                last = pass;
            }
            link(last, e.right);
        }
        number(layers);

        long best = crossings(layers);
        List<List<Node>> bestLayers = copy(layers);
        for (int sweep = 0; sweep < 24 && best > 0; sweep++) {
            boolean down = sweep % 2 == 0;
            for (int i = 1; i < count; i++) {
                sortByNeighbours(layers.get(down ? i : count - 1 - i), down);
            }
            swapNeighbours(layers);
            long now = crossings(layers);
            if (now < best) {
                best = now;
                bestLayers = copy(layers);
            }
        }
        number(bestLayers);
        return bestLayers;
    }

    private static void link(Node a, Node b) {
        a.next.add(b);
        b.previous.add(a);
    }

    private static List<List<Node>> copy(List<List<Node>> layers) {
        List<List<Node>> result = new ArrayList<List<Node>>();
        for (List<Node> layer : layers) result.add(new ArrayList<Node>(layer));
        return result;
    }

    private static void number(List<List<Node>> layers) {
        for (List<Node> layer : layers) numberLayer(layer);
    }

    private static void numberLayer(List<Node> layer) {
        for (int i = 0; i < layer.size(); i++) layer.get(i).order = i;
    }

    private static void sortByNeighbours(List<Node> layer, boolean usePrevious) {
        for (Node n : layer) {
            List<Node> neighbours = usePrevious ? n.previous : n.next;
            if (neighbours.isEmpty()) {
                n.key = n.order;
                continue;
            }
            double sum = 0;
            for (Node m : neighbours) sum += m.order;
            n.key = sum / neighbours.size();
        }
        Collections.sort(layer, new Comparator<Node>() {
            public int compare(Node a, Node b) {
                return Double.compare(a.key, b.key);
            }
        });
        numberLayer(layer);
    }

    /** Swaps tables that are next to each other while that removes crossings. */
    private static void swapNeighbours(List<List<Node>> layers) {
        boolean improved = true;
        for (int pass = 0; pass < 8 && improved; pass++) {
            improved = false;
            for (List<Node> layer : layers) {
                for (int i = 0; i + 1 < layer.size(); i++) {
                    Node a = layer.get(i);
                    Node b = layer.get(i + 1);
                    int now = pairCrossings(a.previous, b.previous) + pairCrossings(a.next, b.next);
                    if (now == 0) continue;
                    int swapped = pairCrossings(b.previous, a.previous) + pairCrossings(b.next, a.next);
                    if (swapped < now) {
                        layer.set(i, b);
                        layer.set(i + 1, a);
                        b.order = i;
                        a.order = i + 1;
                        improved = true;
                    }
                }
            }
        }
    }

    /** Crossings between the lines of two tables when the first one is above. */
    private static int pairCrossings(List<Node> above, List<Node> below) {
        int result = 0;
        for (Node a : above) {
            for (Node b : below) {
                if (a.order > b.order) result++;
            }
        }
        return result;
    }

    private static long crossings(List<List<Node>> layers) {
        long result = 0;
        for (int l = 0; l + 1 < layers.size(); l++) {
            int size = layers.get(l + 1).size();
            int[] tree = new int[size + 1];
            int seen = 0;
            for (Node n : layers.get(l)) {
                for (Node m : n.next) {
                    int notAfter = 0;
                    for (int i = m.order + 1; i > 0; i -= i & -i) notAfter += tree[i];
                    result += seen - notAfter;
                }
                for (Node m : n.next) {
                    for (int i = m.order + 1; i <= size; i += i & -i) tree[i]++;
                    seen++;
                }
            }
        }
        return result;
    }

    // --------------------------- vertical positions --------------------------

    private static void alignVertically(List<List<Node>> layers) {
        for (List<Node> layer : layers) {
            double y = 0;
            for (Node n : layer) {
                n.top = y;
                y += n.height + TABLE_GAP;
            }
        }
        for (int sweep = 0; sweep < 24; sweep++) {
            // the last sweeps look at both sides
            boolean both = sweep >= 16;
            boolean down = sweep % 2 == 0;
            for (int i = 0; i < layers.size(); i++) {
                align(layers.get(down ? i : layers.size() - 1 - i), both || down, both || !down);
            }
        }
        double top = Double.MAX_VALUE;
        for (List<Node> layer : layers) {
            for (Node n : layer) {
                if (n.real != null) top = Math.min(top, n.top);
            }
        }
        for (List<Node> layer : layers) {
            for (Node n : layer) {
                n.top = Math.round(n.top - top);
                n.y = (int) n.top;
            }
        }
    }

    private static void align(List<Node> layer, boolean usePrevious, boolean useNext) {
        int count = layer.size();
        double[] wanted = new double[count];
        double[] weights = new double[count];
        double[] distances = new double[count];
        for (int i = 0; i < count; i++) {
            Node n = layer.get(i);
            double sum = 0;
            double weight = 0;
            for (int side = 0; side < 2; side++) {
                if (side == 0 ? !usePrevious : !useNext) continue;
                for (Node m : side == 0 ? n.previous : n.next) {
                    // long lines should be straight
                    double w = n.real == null && m.real == null ? 4 : 1;
                    sum += m.centre() * w;
                    weight += w;
                }
            }
            wanted[i] = weight == 0 ? n.top : sum / weight - n.tableHeight / 2.0;
            weights[i] = weight == 0 ? 0.1 : weight;
            if (i > 0) {
                Node above = layer.get(i - 1);
                distances[i] = above.height + (above.real != null && n.real != null ? TABLE_GAP : LINE_GAP);
            }
        }
        double[] result = spread(wanted, weights, distances);
        for (int i = 0; i < count; i++) layer.get(i).top = result[i];
    }

    /**
     * Finds the positions nearest to the wanted ones that keep the order and
     * the given minimum distance from each one to the one before it.
     */
    static double[] spread(double[] wanted, double[] weights, double[] distances) {
        int count = wanted.length;
        double[] offsets = new double[count];
        double[] means = new double[count];
        double[] blockWeights = new double[count];
        int[] sizes = new int[count];
        int blocks = 0;
        for (int i = 0; i < count; i++) {
            offsets[i] = i == 0 ? 0 : offsets[i - 1] + distances[i];
            means[blocks] = wanted[i] - offsets[i];
            blockWeights[blocks] = weights[i];
            sizes[blocks++] = 1;
            while (blocks > 1 && means[blocks - 2] > means[blocks - 1]) {
                double total = blockWeights[blocks - 2] + blockWeights[blocks - 1];
                means[blocks - 2] = (means[blocks - 2] * blockWeights[blocks - 2]
                        + means[blocks - 1] * blockWeights[blocks - 1]) / total;
                blockWeights[blocks - 2] = total;
                sizes[blocks - 2] += sizes[blocks - 1];
                blocks--;
            }
        }
        double[] result = new double[count];
        int i = 0;
        for (int b = 0; b < blocks; b++) {
            for (int k = 0; k < sizes[b]; k++, i++) result[i] = means[b] + offsets[i];
        }
        return result;
    }

    // ------------------------ where the lines arrive -------------------------

    // The y of the ports is relative to the table.

    private static void placePorts(List<Node> group, List<Edge> groupEdges) {
        Map<Node, Port> shared = new IdentityHashMap<Node, Port>();
        Map<Node, Port> sharedReversed = new IdentityHashMap<Node, Port>();
        Map<Node, List<Port>> leftSides = new IdentityHashMap<Node, List<Port>>();
        Map<Node, List<Port>> rightSides = new IdentityHashMap<Node, List<Port>>();
        for (Node n : group) {
            leftSides.put(n, new ArrayList<Port>());
            rightSides.put(n, new ArrayList<Port>());
        }
        for (Edge e : groupEdges) {
            boolean leftToRight = e.parent == e.left;
            Map<Node, Port> map = leftToRight ? shared : sharedReversed;
            Port parentPort = map.get(e.parent);
            if (parentPort == null) {
                parentPort = new Port(e.parent, leftToRight);
                map.put(e.parent, parentPort);
                (leftToRight ? rightSides : leftSides).get(e.parent).add(parentPort);
            }
            Port childPort = new Port(e.child, !leftToRight);
            (leftToRight ? leftSides : rightSides).get(e.child).add(childPort);
            parentPort.edges.add(e);
            childPort.edges.add(e);
            e.leftPort = leftToRight ? parentPort : childPort;
            e.rightPort = leftToRight ? childPort : parentPort;
        }
        // absolute positions while they are being placed
        for (Edge e : groupEdges) {
            e.leftPort.y = e.left.centre();
            e.rightPort.y = e.right.centre();
        }
        for (int pass = 0; pass < 6; pass++) {
            for (List<Port> side : (pass % 2 == 0 ? leftSides : rightSides).values()) {
                placeSide(side);
            }
        }
    }

    private static void placeSide(List<Port> side) {
        if (side.isEmpty()) return;
        for (Port p : side) {
            double[] ys = new double[p.edges.size()];
            for (int i = 0; i < ys.length; i++) ys[i] = p.oppositeY(p.edges.get(i));
            Arrays.sort(ys);
            p.wanted = ys[(ys.length - 1) / 2];
        }
        Collections.sort(side, new Comparator<Port>() {
            public int compare(Port a, Port b) {
                return Double.compare(a.wanted, b.wanted);
            }
        });
        Node n = side.get(0).node;
        double margin = Math.min(PORT_MARGIN, n.tableHeight / 4.0);
        double from = n.top + margin;
        double to = n.top + n.tableHeight - margin;
        int count = side.size();
        double gap = count == 1 ? 0 : Math.min(PORT_GAP, (to - from) / (count - 1));
        double[] wanted = new double[count];
        double[] weights = new double[count];
        double[] distances = new double[count];
        for (int i = 0; i < count; i++) {
            wanted[i] = Math.max(from, Math.min(to, side.get(i).wanted));
            weights[i] = 1;
            distances[i] = gap;
        }
        double[] ys = spread(wanted, weights, distances);
        for (int i = 0; i < count; i++) {
            side.get(i).y = Math.max(from + i * gap, Math.min(to - (count - 1 - i) * gap, ys[i]));
        }
    }

    // ---------------------------- lines and columns --------------------------

    /**
     * Decides between which columns each line goes up or down, so that it
     * doesn't go over other tables.
     */
    private static void chooseGaps(List<List<Node>> layers, List<Node> group, List<Edge> groupEdges) {
        Map<Port, Boolean> ports = new IdentityHashMap<Port, Boolean>();
        Map<Node, List<Port>> byNode = new IdentityHashMap<Node, List<Port>>();
        for (Node n : group) byNode.put(n, new ArrayList<Port>());
        for (Edge e : groupEdges) {
            for (Port p : new Port[] { e.leftPort, e.rightPort }) {
                p.y = Math.round(p.y);
                if (ports.put(p, true) == null) byNode.get(p.node).add(p);
            }
        }
        for (Node n : group) {
            for (Port p : byNode.get(n)) {
                int now = tablesCrossed(layers, p, p.y);
                if (now == 0) continue;
                // look for a free way from another height of the same table
                double original = p.y;
                double best = p.y;
                double bestCost = now;
                double margin = Math.min(PORT_MARGIN, n.tableHeight / 4.0);
                for (double y = n.top + margin; y <= n.top + n.tableHeight - margin; y += 3) {
                    boolean free = true;
                    for (Port other : byNode.get(n)) {
                        if (other != p && other.onRight == p.onRight && Math.abs(other.y - y) < 8) free = false;
                    }
                    if (!free) continue;
                    double cost = tablesCrossed(layers, p, y) + Math.abs(y - original) / 10000;
                    if (cost < bestCost) {
                        bestCost = cost;
                        best = Math.round(y);
                    }
                }
                p.y = best;
            }
        }
        for (Edge e : groupEdges) e.gap = bestGap(layers, e, e.leftPort.y, e.rightPort.y)[0];
    }

    private static int tablesCrossed(List<List<Node>> layers, Port p, double y) {
        int result = 0;
        for (Edge e : p.edges) {
            result += bestGap(layers, e, p.onRight ? y : e.leftPort.y, p.onRight ? e.rightPort.y : y)[1];
        }
        return result;
    }

    /** Returns the best gap for the given line, and how many tables it crosses. */
    private static int[] bestGap(List<List<Node>> layers, Edge e, double leftY, double rightY) {
        int first = e.left.layer;
        int last = e.right.layer - 1;
        int[] best = null;
        for (int i = 0; i <= last - first; i++) {
            // on a tie, the long part is the one that is shared with other lines
            int gap = e.parent == e.left ? last - i : first + i;
            int crossed = 0;
            for (int l = first + 1; l <= last; l++) {
                double y = l <= gap ? leftY : rightY;
                for (Node n : layers.get(l)) {
                    if (n.real != null && y > n.top - 5 && y < n.top + n.height + 5) crossed++;
                }
            }
            if (best == null || crossed < best[1]) best = new int[] { gap, crossed };
        }
        return best;
    }

    private static Rectangle placeColumns(List<List<Node>> layers, List<Edge> groupEdges) {
        int x = 0;
        int width = 0;
        int height = 0;
        for (int l = 0; l < layers.size(); l++) {
            int columnWidth = 0;
            for (Node n : layers.get(l)) {
                n.x = x;
                if (n.real == null) continue;
                columnWidth = Math.max(columnWidth, n.width);
                height = Math.max(height, n.y + n.height);
            }
            width = x + columnWidth;
            List<Trunk> trunks = findTrunks(l, groupEdges);
            int tracks = assignTracks(trunks);
            int used = Math.max(0, tracks - 1) * TRACK_GAP;
            int gap = Math.max(MIN_COLUMN_GAP, used + 2 * TRUNK_MARGIN);
            int firstTrack = x + columnWidth + (gap - used) / 2;
            for (Edge e : groupEdges) {
                if (e.gap == l) e.bendX = x + columnWidth + gap / 2;
            }
            for (Trunk t : trunks) {
                for (Edge e : t.edges) e.bendX = firstTrack + t.track * TRACK_GAP;
            }
            x += columnWidth + gap;
        }
        for (Edge e : groupEdges) {
            // a shared port must be made relative only once
            makeRelative(e.leftPort);
            makeRelative(e.rightPort);
        }
        return new Rectangle(width, height);
    }

    private static void makeRelative(Port p) {
        if (Double.isNaN(p.wanted)) return;
        p.y -= p.node.y;
        p.wanted = Double.NaN;
    }

    private static List<Trunk> findTrunks(int gap, List<Edge> groupEdges) {
        Map<Port, Trunk> byParent = new IdentityHashMap<Port, Trunk>();
        List<Trunk> result = new ArrayList<Trunk>();
        for (Edge e : groupEdges) {
            if (e.gap != gap) continue;
            Port parent = e.parent == e.left ? e.leftPort : e.rightPort;
            Trunk t = byParent.get(parent);
            if (t == null) {
                t = new Trunk();
                byParent.put(parent, t);
                result.add(t);
            }
            t.edges.add(e);
            t.lefts.add((int) e.leftPort.y);
            t.rights.add((int) e.rightPort.y);
        }
        for (int i = result.size() - 1; i >= 0; i--) {
            result.get(i).measure();
            // a straight line has no vertical part
            if (result.get(i).min == result.get(i).max) result.remove(i);
        }
        return result;
    }

    /** Orders the vertical lines of a gap to avoid crossings. Returns the number of tracks. */
    private static int assignTracks(List<Trunk> trunks) {
        List<Trunk> sorted = new ArrayList<Trunk>();
        for (Trunk t : trunks) {
            int bestAt = 0;
            int bestCost = Integer.MAX_VALUE;
            for (int at = 0; at <= sorted.size(); at++) {
                int cost = 0;
                for (int i = 0; i < sorted.size(); i++) {
                    cost += i < at ? trackCost(sorted.get(i), t) : trackCost(t, sorted.get(i));
                }
                if (cost < bestCost) {
                    bestCost = cost;
                    bestAt = at;
                }
            }
            sorted.add(bestAt, t);
        }
        boolean improved = true;
        for (int pass = 0; pass < sorted.size() && improved; pass++) {
            improved = false;
            for (int i = 0; i + 1 < sorted.size(); i++) {
                Trunk a = sorted.get(i);
                Trunk b = sorted.get(i + 1);
                if (trackCost(b, a) < trackCost(a, b)) {
                    sorted.set(i, b);
                    sorted.set(i + 1, a);
                    improved = true;
                }
            }
        }
        int tracks = 0;
        for (int i = 0; i < sorted.size(); i++) {
            Trunk t = sorted.get(i);
            t.track = 0;
            for (int j = 0; j < i; j++) {
                Trunk before = sorted.get(j);
                if (before.max + 8 > t.min && t.max + 8 > before.min) {
                    t.track = Math.max(t.track, before.track + 1);
                }
            }
            tracks = Math.max(tracks, t.track + 1);
        }
        return tracks;
    }

    /** Crossings between two vertical lines and their ends if a is on the left of b. */
    private static int trackCost(Trunk a, Trunk b) {
        int cost = 0;
        for (int y : a.rights) {
            if (y > b.min && y < b.max) cost++;
            for (int other : b.lefts) {
                // they would look like a single line
                if (Math.abs(other - y) < 4) cost += 10;
            }
        }
        for (int y : b.lefts) {
            if (y > a.min && y < a.max) cost++;
        }
        return cost;
    }
}
