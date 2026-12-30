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

package ca.sqlpower.architect.swingui;

import java.awt.Color;
import java.awt.Point;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.JComboBox;

import junit.framework.TestCase;
import ca.sqlpower.architect.ddl.DDLGenerator;
import ca.sqlpower.architect.ddl.DDLUtils;
import ca.sqlpower.architect.ddl.GenericDDLGenerator;
import ca.sqlpower.architect.ddl.Oracle12cPlusDDLGenerator;
import ca.sqlpower.architect.ddl.PostgresDDLGenerator;
import ca.sqlpower.architect.ddl.SQLServer2012PlusDDLGenerator;
import ca.sqlpower.sql.DataSourceCollection;
import ca.sqlpower.sql.JDBCDataSource;
import ca.sqlpower.sql.PlDotIni;
import ca.sqlpower.sqlobject.NativeSQLTypes;
import ca.sqlpower.sqlobject.SQLColumn;
import ca.sqlpower.sqlobject.SQLTable;
import ca.sqlpower.sqlobject.UserDefinedSQLType;

/**
 * Tests the notes, the zoom and the data types of the database of the project.
 */
public class TestProjectDatabaseAndNotes extends TestCase {

    private ArchitectSwingSession session;
    private PlayPen pp;
    private TablePane pane;
    private PlDotIni ini;

    @Override
    protected void setUp() throws Exception {
        session = new TestingArchitectSwingSessionContext().createSession();
        pp = session.getPlayPen();
        ini = new PlDotIni();
        ini.read(getClass().getResourceAsStream("/ca/sqlpower/sql/default_database_types.ini"));
        SQLTable table = new SQLTable(session.getTargetDatabase(), true);
        table.setName("sale");
        session.getTargetDatabase().addChild(table);
        pane = new TablePane(table, pp.getContentPane());
        pp.addTablePane(pane, new Point(50, 50));
    }

    @SuppressWarnings("unchecked")
    private DataSourceCollection<JDBCDataSource> types() {
        return (DataSourceCollection<JDBCDataSource>) (DataSourceCollection<?>) ini;
    }

    private SQLColumn column(UserDefinedSQLType type, int precision, int scale) throws Exception {
        SQLColumn column = new SQLColumn(pane.getModel(), "c" + pane.getModel().getColumns().size(),
                type.getType(), precision, scale);
        column.getUserDefinedSQLType().setUpstreamType(type);
        pane.getModel().addColumn(column);
        return column;
    }

    /** What the user sees is what the script has, for every type of every database. */
    public void testDiagramAndScriptHaveTheSameTypes() throws Exception {
        List<Class<? extends DDLGenerator>> generators = DDLUtils.getDDLTypes(types());
        assertTrue(generators.contains(SQLServer2012PlusDDLGenerator.class));
        assertTrue(generators.contains(Oracle12cPlusDDLGenerator.class));
        int platforms = 0;
        for (Class<? extends DDLGenerator> type : generators) {
            DDLGenerator generator = type.newInstance();
            String platform = DDLUtils.getPlatformName(generator);
            List<UserDefinedSQLType> list = NativeSQLTypes.getTypes(platform, ini.getSQLTypes());
            if (list.isEmpty()) continue;
            platforms++;
            for (UserDefinedSQLType sqlType : list) {
                SQLColumn column = column(sqlType, 12, 0);
                String shown = DDLUtils.getTypeName(column, platform);
                String script = generator.columnType(column);
                assertTrue(platform + ": " + shown + " / " + script,
                        script.replace(" ", "").startsWith(shown.replace(" ", "")));
                assertTrue(shown.startsWith(sqlType.getPhysicalName(platform)));
            }
        }
        assertTrue("platforms: " + platforms, platforms >= 9);
    }

    public void testNamesOfTypes() throws Exception {
        SQLColumn price = column(ini.getSQLType("DECIMAL"), 10, 2);
        SQLColumn id = column(ini.getSQLType("UUID"), 0, 0);
        assertEquals("NUMBER(10, 2)", DDLUtils.getTypeName(price, "Oracle 12c+"));
        assertEquals("NUMERIC(10, 2)", DDLUtils.getTypeName(price, "PostgreSQL"));
        assertEquals(price.getTypeName(), DDLUtils.getTypeName(price, "GENERIC"));
        assertEquals("RAW(16)", DDLUtils.getTypeName(id, "Oracle 12c+"));
        assertEquals("UUID", DDLUtils.getTypeName(id, "PostgreSQL"));
    }

    public void testTheDatabaseChangesTheSizeOfTables() throws Exception {
        column(ini.getSQLType("TIMESTAMP WITH TIME ZONE"), 0, 0);
        session.setDDLGenerator(new PostgresDDLGenerator());
        int narrow = pane.getPreferredSize().width;
        assertEquals("PostgreSQL", ProjectDatabase.getPlatform(session));
        session.setDDLGenerator(new Oracle12cPlusDDLGenerator());
        assertTrue(pane.getPreferredSize().width > narrow);
        session.setDDLGenerator(new GenericDDLGenerator());
        assertEquals("GENERIC", ProjectDatabase.getPlatform(session));
    }

    public void testDefaultSchemaIsNotKept() throws Exception {
        JComboBox<ProjectDatabase.Option> combo = new JComboBox<ProjectDatabase.Option>();
        PostgresDDLGenerator postgres = new PostgresDDLGenerator();
        String defaultSchema = postgres.getTargetSchema();
        assertNotNull(defaultSchema);
        session.setDDLGenerator(postgres);
        choose(combo, new SQLServer2012PlusDDLGenerator());
        assertEquals("SQL Server 2012+", ProjectDatabase.getPlatform(session));
        assertEquals(new SQLServer2012PlusDDLGenerator().getTargetSchema(), session.getDDLGenerator().getTargetSchema());
        session.getDDLGenerator().setTargetSchema("sales");
        choose(combo, new Oracle12cPlusDDLGenerator());
        assertEquals("sales", session.getDDLGenerator().getTargetSchema());
    }

    private void choose(JComboBox<ProjectDatabase.Option> combo, DDLGenerator generator) {
        ProjectDatabase.Option option = new ProjectDatabase.Option(generator);
        combo.addItem(option);
        combo.setSelectedItem(option);
        ProjectDatabase.apply(session, combo);
    }

    public void testNotesAndUndo() {
        TableNote note = new TableNote("Check <this> & \"that\"\n\u2022 \u00e1\u00f1", TableNote.COLOURS[2], 0, 0, 200);
        pane.addNote(note);
        assertEquals(1, pane.getNotes().size());
        assertEquals(note.getText(), pane.getNotes().get(0).getText());
        TableNote placed = pane.getNotes().get(0);
        pane.setNote(0, placed.at(300, -20));
        assertEquals(300, pane.getNotes().get(0).getX());
        session.getUndoManager().undo();
        assertEquals(placed, pane.getNotes().get(0));
        session.getUndoManager().undo();
        assertTrue(pane.getNotes().isEmpty());
        session.getUndoManager().redo();
        assertEquals(Collections.singletonList(placed), pane.getNotes());
    }

    public void testSaveAndLoadNotes() throws Exception {
        pane.addNote(new TableNote("Line 1\n\n\t<b> & \"x\" \u00e1\u00f1\u20ac", new Color(0x123456), 0, 0, 210));
        pane.addNote(new TableNote("Second", null, 0, 0, 150));
        List<TableNote> saved = new ArrayList<TableNote>(pane.getNotes());

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ((SwingUIProjectLoader) session.getProjectLoader()).save(out, "utf-8");
        ArchitectSwingSession loaded = new TestingArchitectSwingSessionContext().createSession();
        new SwingUIProjectLoader(loaded).load(
                new BufferedInputStream(new ByteArrayInputStream(out.toByteArray())), ini);
        List<TablePane> panes = loaded.getPlayPen().getContentPane().getChildren(TablePane.class);
        assertEquals(1, panes.size());
        assertEquals(saved, panes.get(0).getNotes());
    }

    public void testZoomLimits() {
        PlayPenNavigation.zoomAt(pp, new Point(10, 10), 100);
        assertEquals(4.0, pp.getZoom(), 1e-9);
        PlayPenNavigation.zoomAt(pp, new Point(10, 10), 0.0001);
        assertEquals(0.1, pp.getZoom(), 1e-9);
    }
}
