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

import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JList;

import org.apache.log4j.Logger;

import ca.sqlpower.architect.ddl.DDLGenerator;
import ca.sqlpower.architect.ddl.DDLUtils;
import ca.sqlpower.architect.ddl.GenericDDLGenerator;
import ca.sqlpower.sqlobject.SQLTypePhysicalPropertiesProvider;

/**
 * The database that a project is designed for. It decides which data types are
 * offered for the columns and the names that they have in the diagram. It's the
 * same setting as the database type of the "Forward engineer" window: the DDL
 * generator of the session.
 */
public final class ProjectDatabase {

    private static final Logger logger = Logger.getLogger(ProjectDatabase.class);

    /**
     * One of the databases that the user can choose.
     */
    static final class Option {
        private final DDLGenerator generator;
        private final String platform;
        private final String label;

        Option(DDLGenerator generator) {
            this.generator = generator;
            this.platform = DDLUtils.getPlatformName(generator);
            this.label = labelFor(platform, generator);
        }

        String getPlatform() {
            return platform;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private ProjectDatabase() {
        // only static methods
    }

    /**
     * Returns the name of the database platform of the project, as it is used by
     * the data types.
     */
    public static String getPlatform(ArchitectSwingSession session) {
        DDLGenerator generator = session == null ? null : session.getDDLGenerator();
        return generator == null ? SQLTypePhysicalPropertiesProvider.GENERIC_PLATFORM
                : DDLUtils.getPlatformName(generator);
    }

    /**
     * Creates a combo box to choose the database, with the current one of the
     * project selected.
     */
    static JComboBox<Option> createComboBox(ArchitectSwingSession session) {
        DDLGenerator current = session.getDDLGenerator();
        List<Class<? extends DDLGenerator>> classes = new ArrayList<Class<? extends DDLGenerator>>();
        classes.add(GenericDDLGenerator.class);
        if (session.getDataSources() != null) {
            for (Class<? extends DDLGenerator> type : DDLUtils.getDDLTypes(session.getDataSources())) {
                if (!classes.contains(type)) classes.add(type);
            }
        }
        if (current != null && !classes.contains(current.getClass())) classes.add(current.getClass());

        List<Option> options = new ArrayList<Option>();
        Option selected = null;
        for (Class<? extends DDLGenerator> type : classes) {
            try {
                Option option = new Option(type.getDeclaredConstructor().newInstance());
                options.add(option);
                if (current != null && type == current.getClass()) selected = option;
            } catch (Exception e) {
                logger.warn("Can't offer the database of " + type, e);
            }
        }
        JComboBox<Option> combo = new JComboBox<Option>(options.toArray(new Option[options.size()]));
        combo.setMaximumRowCount(20);
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                    boolean isSelected, boolean cellHasFocus) {
                return super.getListCellRendererComponent(list, String.valueOf(value), index, isSelected, cellHasFocus);
            }
        });
        combo.setToolTipText(Messages.getString("UI.database.tip")); //$NON-NLS-1$
        if (selected != null) combo.setSelectedItem(selected);
        return combo;
    }

    /**
     * Makes the database that is selected in the combo box the one of the
     * project.
     */
    static void apply(ArchitectSwingSession session, JComboBox<Option> combo) {
        Option option = (Option) combo.getSelectedItem();
        DDLGenerator old = session.getDDLGenerator();
        if (option == null || (old != null && old.getClass() == option.generator.getClass())) return;
        DDLGenerator generator = option.generator;
        if (old != null) {
            // What the user wrote is kept, but not the defaults of the old
            // database, such as the "public" schema of PostgreSQL
            DDLGenerator defaults = newDefault(old);
            String catalog = old.getTargetCatalog();
            String schema = old.getTargetSchema();
            if (catalog != null && !catalog.equals(defaults.getTargetCatalog())) generator.setTargetCatalog(catalog);
            if (schema != null && !schema.equals(defaults.getTargetSchema())) generator.setTargetSchema(schema);
        }
        // The same as the "Forward engineer" window does
        generator.setAllowConnection(generator.getClass() == GenericDDLGenerator.class);
        session.setDDLGenerator(generator);
        if (session.getProjectLoader() != null) session.getProjectLoader().setModified(true);
    }

    private static DDLGenerator newDefault(DDLGenerator generator) {
        try {
            return generator.getClass().getDeclaredConstructor().newInstance();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String labelFor(String platform, DDLGenerator generator) {
        if (generator.getClass() == GenericDDLGenerator.class) {
            return Messages.getString("UI.database.generic"); //$NON-NLS-1$
        } else if (platform.equals("Oracle 10g")) { //$NON-NLS-1$
            return "Oracle 9i / 10g / 11g"; //$NON-NLS-1$
        } else if (platform.equals("SQL Server 2005")) { //$NON-NLS-1$
            return "SQL Server 2005 / 2008"; //$NON-NLS-1$
        } else if (platform.equals(SQLTypePhysicalPropertiesProvider.GENERIC_PLATFORM)) {
            return generator.getName();
        }
        return platform;
    }
}
