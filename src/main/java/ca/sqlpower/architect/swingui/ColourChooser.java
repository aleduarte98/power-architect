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
import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JPanel;
import javax.swing.MenuSelectionManager;

import ca.sqlpower.swingui.ColorIcon;
import ca.sqlpower.swingui.ColourScheme;

/**
 * A grid with the colours the user can choose from. It can be used in a menu
 * or in a dialog.
 */
public class ColourChooser extends JPanel {

    public interface ColourListener {
        void colourChosen(Color colour);
    }

    /** For the title of the tables: soft, medium, strong and dark colours. */
    public static final Color[] TABLE_COLOURS = merge(ColourScheme.BACKGROUND_COLOURS,
        0xcfe8f3, 0xc5ecec,
        0x9aa5b1, 0x7fb2e5, 0x63c2c9, 0x7cc47f, 0xf2cf4a, 0xf5a653, 0xef8080, 0xb794e0,
        0x5b6770, 0x2f80d0, 0x12919d, 0x3a9a4a, 0xd4a200, 0xe0701a, 0xd03c3c, 0x8a4fc4,
        0x2f3a45, 0x174a85, 0x0b5a63, 0x1f5c2c, 0x7a5c00, 0x8a3f0a, 0x7d1f1f, 0x4c2680,
        0xffd6e7, 0xf48fb1, 0xc2185b, 0x880e4f, 0xd7ccc8, 0xa1887f, 0x6d4c41, 0x000000);

    public static final Color[] TEXT_COLOURS = merge(ColourScheme.FOREGROUND_COLOURS,
        0xffffff, 0xd0d7de, 0x90a4ae,
        0x90caf9, 0x0288d1, 0x00838f, 0x00695c, 0x2e7d32, 0xa5d6a7, 0xffd54f, 0xffab91,
        0xf48fb1, 0xc2185b, 0x880e4f, 0x7d1f1f, 0x6d4c41, 0xb39ddb, 0x4a148c, 0x1a237e);

    private static Color[] merge(Color[] first, int... others) {
        Set<Color> result = new LinkedHashSet<Color>();
        for (Color c : first) result.add(new Color(c.getRGB()));
        for (int rgb : others) result.add(new Color(rgb));
        return result.toArray(new Color[result.size()]);
    }

    /**
     * @param colours the colours to show
     * @param columns colours in each row
     * @param dialogOwner if not null, there is a button to choose any other
     *            colour in a dialog, which will belong to this component
     */
    public ColourChooser(Color[] colours, int columns, final Component dialogOwner, final ColourListener listener) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        setOpaque(false);
        JPanel grid = new JPanel(new GridLayout(0, columns, 4, 4));
        grid.setOpaque(false);
        for (final Color colour : colours) {
            JButton button = new JButton(new ColorIcon(26, 20, colour));
            button.setMargin(new Insets(0, 0, 0, 0));
            button.setBorder(BorderFactory.createLineBorder(new Color(128, 128, 128, 120)));
            button.setPreferredSize(new Dimension(27, 21));
            button.setToolTipText(toHex(colour));
            button.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    MenuSelectionManager.defaultManager().clearSelectedPath();
                    listener.colourChosen(colour);
                }
            });
            grid.add(button);
        }
        grid.setAlignmentX(0f);
        add(grid);
        if (dialogOwner != null) {
            JButton other = new JButton(Messages.getString("UI.colour.other")); //$NON-NLS-1$
            other.addActionListener(new ActionListener() {
                public void actionPerformed(ActionEvent e) {
                    MenuSelectionManager.defaultManager().clearSelectedPath();
                    Color colour = askForColour(dialogOwner, null);
                    if (colour != null) listener.colourChosen(colour);
                }
            });
            JPanel row = new JPanel(new GridLayout(1, 1));
            row.setOpaque(false);
            row.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
            row.add(other);
            row.setAlignmentX(0f);
            add(row);
        }
    }

    /** Lets the user choose any colour. Returns null if the dialog is cancelled. */
    public static Color askForColour(Component owner, Color current) {
        Color c = JColorChooser.showDialog(owner, Messages.getString("UI.colour.title"), current); //$NON-NLS-1$
        // colours are saved without transparency
        return c == null ? null : new Color(c.getRGB());
    }

    private static String toHex(Color c) {
        return String.format("#%06X", c.getRGB() & 0xffffff); //$NON-NLS-1$
    }
}
