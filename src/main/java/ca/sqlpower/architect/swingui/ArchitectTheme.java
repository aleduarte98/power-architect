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
import java.awt.Insets;
import java.util.Collections;
import java.util.Locale;
import java.util.prefs.Preferences;

import javax.swing.JComponent;
import javax.swing.UIManager;

import org.apache.log4j.Logger;

import ca.sqlpower.architect.ArchitectVersion;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * The light and dark look of the application, and the colours that go with
 * each one in the diagrams.
 * <p>
 * The colours of a diagram depend on the background of the play pen it is
 * painted on and not on the current theme: printing and exporting use their
 * own play pens with a white background, so they always come out light.
 */
public final class ArchitectTheme {

    private static final Logger logger = Logger.getLogger(ArchitectTheme.class);

    private static final String PREFS_DARK = "SwingUserSettings.DARK_THEME"; //$NON-NLS-1$
    private static final String PREFS_GRID = "SwingUserSettings.SHOW_GRID"; //$NON-NLS-1$

    /**
     * The title colour every table has until the user picks another. It is
     * stored in the project files, so it is translated to the colour of the
     * palette when painting instead of being changed in the model.
     */
    private static final Color DEFAULT_HEADER = new Color(240, 240, 240);

    /** The colours used to paint a diagram. */
    public static final class Palette {
        public final Color canvas, grid, surface, border, line, text, mutedText;
        public final Color header, headerText, selectedRow, selection;

        private Palette(int canvas, int grid, int surface, int border, int line, int text, int mutedText,
                int header, int headerText, int selectedRow, int selection) {
            this.canvas = new Color(canvas);
            this.grid = new Color(grid);
            this.surface = new Color(surface);
            this.border = new Color(border);
            this.line = new Color(line);
            this.text = new Color(text);
            this.mutedText = new Color(mutedText);
            this.header = new Color(header);
            this.headerText = new Color(headerText);
            this.selectedRow = new Color(selectedRow);
            this.selection = new Color(selection);
        }
    }

    public static final Palette LIGHT = new Palette(0xF6F8F7, 0xE6EBE8, 0xFFFFFF, 0x8FA39A, 0x4A5A53,
            0x1C2622, 0x66756E, 0x2B7A55, 0xFFFFFF, 0xD5EBDF, 0xFF6600);

    public static final Palette DARK = new Palette(0x1D2220, 0x282F2C, 0x2A312E, 0x5B6B64, 0xA9B8B1,
            0xE3E9E6, 0x9AA8A2, 0x2F7F5A, 0xFFFFFF, 0x34574A, 0xFF8533);

    private static boolean dark = false;
    private static boolean gridVisible = true;

    private ArchitectTheme() {
        // static methods only
    }

    /** The same preferences node the session context uses. */
    static Preferences getPrefs() {
        return Preferences.userNodeForPackage(ArchitectVersion.class);
    }

    /** Reads the saved choice and sets the look and feel. */
    public static void install() {
        Preferences prefs = getPrefs();
        dark = prefs.getBoolean(PREFS_DARK, false);
        gridVisible = prefs.getBoolean(PREFS_GRID, true);
        applyLookAndFeel();
    }

    private static void applyLookAndFeel() {
        FlatLaf.setGlobalExtraDefaults(Collections.singletonMap(
                "@accentColor", dark ? "#3FA377" : "#2B7A55")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        try {
            UIManager.setLookAndFeel(dark ? new FlatDarkLaf() : new FlatLightLaf());
        } catch (Exception e) {
            logger.error("Unable to set the look and feel. Continuing with default.", e); //$NON-NLS-1$
        }
        UIManager.put("Component.arc", 8); //$NON-NLS-1$
        UIManager.put("Button.arc", 8); //$NON-NLS-1$
        UIManager.put("TextComponent.arc", 8); //$NON-NLS-1$
        UIManager.put("ScrollBar.thumbArc", 999); //$NON-NLS-1$
        UIManager.put("ScrollBar.thumbInsets", new Insets(2, 2, 2, 2)); //$NON-NLS-1$
        UIManager.put("ScrollBar.showButtons", false); //$NON-NLS-1$
        UIManager.put("Button.toolbar.margin", new Insets(5, 5, 5, 5)); //$NON-NLS-1$

        // The JDK has no Spanish texts for its own dialogs.
        if ("es".equals(Locale.getDefault().getLanguage())) { //$NON-NLS-1$
            UIManager.put("OptionPane.yesButtonText", "Sí"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.noButtonText", "No"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.okButtonText", "Aceptar"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.cancelButtonText", "Cancelar"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.titleText", "Selecciona una opción"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.inputDialogTitle", "Entrada"); //$NON-NLS-1$ //$NON-NLS-2$
            UIManager.put("OptionPane.messageDialogTitle", "Mensaje"); //$NON-NLS-1$ //$NON-NLS-2$
            String[] colourChooser = {
                "okText", "Aceptar", "cancelText", "Cancelar", "resetText", "Restablecer",
                "previewText", "Vista previa", "swatchesNameText", "Muestras",
                "swatchesRecentText", "Recientes:", "sampleText", "Texto de ejemplo" };
            for (int i = 0; i < colourChooser.length; i += 2) {
                UIManager.put("ColorChooser." + colourChooser[i], colourChooser[i + 1]); //$NON-NLS-1$
            }
            String[] fileChooser = {
                "openButtonText", "Abrir", "saveButtonText", "Guardar", "cancelButtonText", "Cancelar",
                "openDialogTitleText", "Abrir", "saveDialogTitleText", "Guardar",
                "openButtonToolTipText", "Abrir el archivo seleccionado",
                "saveButtonToolTipText", "Guardar el archivo seleccionado",
                "cancelButtonToolTipText", "Cerrar este cuadro de diálogo",
                "lookInLabelText", "Buscar en:", "saveInLabelText", "Guardar en:",
                "fileNameLabelText", "Nombre de archivo:", "folderNameLabelText", "Nombre de carpeta:",
                "filesOfTypeLabelText", "Archivos de tipo:", "acceptAllFileFilterText", "Todos los archivos",
                "upFolderToolTipText", "Subir un nivel", "homeFolderToolTipText", "Inicio",
                "newFolderToolTipText", "Crear carpeta", "listViewButtonToolTipText", "Lista",
                "detailsViewButtonToolTipText", "Detalles", "fileNameHeaderText", "Nombre",
                "fileSizeHeaderText", "Tamaño", "fileTypeHeaderText", "Tipo",
                "fileDateHeaderText", "Fecha de modificación",
                "directoryOpenButtonText", "Abrir",
                "directoryOpenButtonToolTipText", "Abrir la carpeta seleccionada" };
            for (int i = 0; i < fileChooser.length; i += 2) {
                UIManager.put("FileChooser." + fileChooser[i], fileChooser[i + 1]); //$NON-NLS-1$
            }
        }
        JComponent.setDefaultLocale(Locale.getDefault());
    }

    public static boolean isDark() {
        return dark;
    }

    /** Changes the theme of the windows that are open and remembers it. */
    public static void setDark(boolean newDark) {
        if (dark == newDark) return;
        dark = newDark;
        getPrefs().putBoolean(PREFS_DARK, dark);
        applyLookAndFeel();
        FlatLaf.updateUI();
    }

    public static boolean isGridVisible() {
        return gridVisible;
    }

    public static void setGridVisible(boolean visible) {
        gridVisible = visible;
        getPrefs().putBoolean(PREFS_GRID, visible);
    }

    /** The palette of the current theme. */
    public static Palette getPalette() {
        return dark ? DARK : LIGHT;
    }

    /** The palette to use for painting on the given play pen. */
    public static Palette getPalette(PlayPen pp) {
        if (pp == null || pp.getBackground() == null) return LIGHT;
        return luminance(pp.getBackground()) < 0.2 ? DARK : LIGHT;
    }

    /** True if the user has not chosen title colours for this component. */
    private static boolean hasDefaultColours(PlayPenComponent c) {
        return DEFAULT_HEADER.equals(c.getBackgroundColor()) && Color.BLACK.equals(c.getForegroundColor());
    }

    public static Color headerColour(PlayPenComponent c, Palette p) {
        return hasDefaultColours(c) ? p.header : c.getBackgroundColor();
    }

    public static Color headerTextColour(PlayPenComponent c, Palette p) {
        if (hasDefaultColours(c)) return p.headerText;
        Color text = c.getForegroundColor();
        // black is the default, so it may not have been chosen for this background
        if (Color.BLACK.equals(text) && contrast(text, c.getBackgroundColor()) < 4.5) return Color.WHITE;
        return text;
    }

    /**
     * Returns the wanted colour, or the fallback if the wanted one is plain
     * black (the default) or can't be read on the given background.
     */
    public static Color readable(Color wanted, Color background, Color fallback) {
        if (wanted == null || Color.BLACK.equals(wanted)) return fallback;
        return contrast(wanted, background) < 2 ? fallback : wanted;
    }

    static double contrast(Color a, Color b) {
        double la = luminance(a) + 0.05;
        double lb = luminance(b) + 0.05;
        return la > lb ? la / lb : lb / la;
    }

    private static double luminance(Color c) {
        return 0.2126 * linear(c.getRed()) + 0.7152 * linear(c.getGreen()) + 0.0722 * linear(c.getBlue());
    }

    private static double linear(int channel) {
        double v = channel / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }
}
