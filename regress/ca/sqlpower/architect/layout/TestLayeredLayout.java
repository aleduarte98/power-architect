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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import junit.framework.TestCase;
import ca.sqlpower.architect.swingui.ArchitectSwingSession;
import ca.sqlpower.architect.swingui.PlayPen;
import ca.sqlpower.architect.swingui.Relationship;
import ca.sqlpower.architect.swingui.TableNote;
import ca.sqlpower.architect.swingui.TablePane;
import ca.sqlpower.architect.swingui.TestingArchitectSwingSessionContext;
import ca.sqlpower.sqlobject.SQLColumn;
import ca.sqlpower.sqlobject.SQLRelationship;
import ca.sqlpower.sqlobject.SQLTable;

public class TestLayeredLayout extends TestCase {

    private PlayPen pp;
    private final Map<String, TablePane> panes = new HashMap<String, TablePane>();

    @Override
    protected void setUp() throws Exception {
        ArchitectSwingSession session = new TestingArchitectSwingSessionContext().createSession();
        pp = session.getPlayPen();
    }

    public void testParentsAreOnTheLeft() throws Exception {
        relate("country", "city");
        relate("city", "person");
        relate("person", "customer");
        relate("customer", "sale");
        relate("person", "employee");
        relate("employee", "sale");
        layout();
        for (Relationship r : relationships()) {
            Rectangle parent = r.getPkTable().getBounds();
            assertTrue(r.getPkTable().getName() + " -> " + r.getFkTable().getName(),
                    parent.x + parent.width < r.getFkTable().getX());
        }
        assertNoOverlaps();
    }

    public void testCyclesAndSelfReferences() throws Exception {
        relate("a", "b");
        relate("b", "c");
        relate("c", "a");
        relate("a", "a");
        relate("b", "a");
        layout();
        assertNoOverlaps();
    }

    public void testIsolatedTablesAndNegativePositions() throws Exception {
        for (int i = 0; i < 9; i++) pane("t" + i);
        relate("t0", "t1");
        layout();
        assertNoOverlaps();
        for (TablePane tp : panes.values()) assertTrue(tp.getX() >= 0 && tp.getY() >= 0);
    }

    public void testLinesDoNotCrossOtherTables() throws Exception {
        String[] parents = { "a", "a", "b", "b", "c", "d", "d", "e", "f", "a", "c" };
        String[] children = { "b", "c", "d", "e", "e", "f", "g", "g", "h", "h", "h" };
        for (int i = 0; i < parents.length; i++) relate(parents[i], children[i]);
        layout();
        assertNoOverlaps();
        for (Relationship r : relationships()) {
            for (TablePane tp : panes.values()) {
                if (tp == r.getPkTable() || tp == r.getFkTable()) continue;
                Rectangle inside = tp.getBounds();
                inside.grow(-3, -3);
                assertFalse(r.getPkTable().getName() + " -> " + r.getFkTable().getName() + " crosses " + tp.getName(),
                        r.intersects(inside));
            }
        }
    }

    public void testSameResultWhenRepeated() throws Exception {
        relate("a", "b");
        relate("a", "c");
        relate("b", "d");
        relate("c", "d");
        layout();
        Map<String, Point> first = new HashMap<String, Point>();
        for (TablePane tp : panes.values()) first.put(tp.getName(), tp.getLocation());
        layout();
        for (TablePane tp : panes.values()) assertEquals(first.get(tp.getName()), tp.getLocation());
    }

    public void testNotesDoNotCoverTables() throws Exception {
        for (String child : new String[] { "b", "c", "d" }) relate("a", child);
        for (TablePane tp : panes.values()) {
            tp.addNote(new TableNote("Some text\nin several\nlines", null, 0, 0, 180));
        }
        layout();
        List<Rectangle> all = new ArrayList<Rectangle>();
        for (TablePane tp : panes.values()) {
            Rectangle notes = tp.getStackedNotesBounds();
            notes.translate(tp.getX(), tp.getY());
            all.add(notes);
        }
        for (Rectangle notes : all) {
            for (TablePane tp : panes.values()) assertFalse(notes.intersects(tp.getBounds()));
        }
    }

    public void testEmpty() {
        layout();
    }

    private TablePane pane(String name) throws Exception {
        TablePane tp = panes.get(name);
        if (tp == null) {
            SQLTable table = new SQLTable(pp.getSession().getTargetDatabase(), true);
            table.setName(name);
            SQLColumn id = new SQLColumn(table, "id_" + name, 4, 10, 0);
            table.addColumn(id);
            table.addToPK(id);
            pp.getSession().getTargetDatabase().addChild(table);
            tp = new TablePane(table, pp.getContentPane());
            pp.addTablePane(tp, new Point(10 + panes.size() * 7, 10));
            panes.put(name, tp);
        }
        return tp;
    }

    private void relate(String parent, String child) throws Exception {
        TablePane p = pane(parent);
        TablePane c = pane(child);
        SQLRelationship model = new SQLRelationship();
        model.setName(parent + "_" + child);
        model.attachRelationship(p.getModel(), c.getModel(), true);
    }

    private List<Relationship> relationships() {
        return pp.getContentPane().getChildren(Relationship.class);
    }

    private void layout() {
        LayeredLayout layout = new LayeredLayout();
        layout.setup(pp.getContentPane().getChildren(TablePane.class), relationships(), new Rectangle(0, 0, 1000, 700));
        while (!layout.isDone()) layout.nextFrame();
        layout.done();
    }

    private void assertNoOverlaps() {
        List<TablePane> all = new ArrayList<TablePane>(panes.values());
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                assertFalse(all.get(i).getName() + " and " + all.get(j).getName(),
                        all.get(i).getBounds().intersects(all.get(j).getBounds()));
            }
        }
    }
}
