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

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.net.URL;

import javax.swing.Action;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.HyperlinkEvent;
import javax.swing.event.HyperlinkListener;
import javax.swing.text.html.HTMLEditorKit;

import ca.sqlpower.architect.ArchitectVersion;
import ca.sqlpower.swingui.SPSUtils;
import ca.sqlpower.util.BrowserUtil;

/**
 * Creates a JPanel that is the Welcome Screen, for adding to the main window.
 */
public class WelcomeScreen {

    private final ArchitectSwingSessionContext context;
    
    private JCheckBox showPrefsAgain;

    public WelcomeScreen(ArchitectSwingSessionContext context) {
        this.context = context;
    }
    
    /**
     * The contents of the Welcome Screen text.
     */
    private static String createHTML() {
        Color link = UIManager.getColor("Component.linkColor"); //$NON-NLS-1$
        String linkStyle = link == null ? "" : //$NON-NLS-1$
            String.format("a {color: #%06x;}", link.getRGB() & 0xffffff); //$NON-NLS-1$
        return "<html><head><style>" + linkStyle + " p {margin: 0 0 8 0;}</style></head><body>" + //$NON-NLS-1$ //$NON-NLS-2$
            "<p>" + Messages.getString("WelcomeScreen.forInfo") + "</p>" + //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "<p>" + Messages.getString("WelcomeScreen.userGuide", ArchitectSwingSessionContext.USER_GUIDE_URL) + "</p>" + //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "<p>" + Messages.getString("WelcomeScreen.communityForum", ArchitectSwingSessionContext.COMMUNITY_FORUM_URL) + "</p>" + //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "<p>" + Messages.getString("WelcomeScreen.premiumSupport", ArchitectSwingSessionContext.PREMIUM_SUPPORT_URL) + "</p>" + //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "</body></html>"; //$NON-NLS-1$
    }

    /**
     * The coloured band at the top of the dialog.
     */
    private static JPanel createHeader() {
        JPanel header = new JPanel(new BorderLayout(18, 0)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setPaint(new GradientPaint(0, 0, new Color(0x2B7A55), getWidth(), getHeight(), new Color(0x14432E)));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(new Color(255, 255, 255, 18));
                for (int x = 0; x < getWidth(); x += 20) {
                    g2.drawLine(x, 0, x, getHeight());
                }
                for (int y = 0; y < getHeight(); y += 20) {
                    g2.drawLine(0, y, getWidth(), y);
                }
                g2.dispose();
            }
        };
        header.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        ImageIcon logo = new ImageIcon(WelcomeScreen.class.getResource("/icons/architect128.png")); //$NON-NLS-1$
        header.add(new JLabel(new ImageIcon(logo.getImage().getScaledInstance(80, 80, Image.SCALE_SMOOTH))), BorderLayout.WEST);

        JPanel text = new JPanel(new GridLayout(0, 1, 0, 2));
        text.setOpaque(false);
        text.add(headerLabel("SQL Power Architect " + ArchitectVersion.APP_FULL_VERSION, Font.BOLD, 12, Color.WHITE)); //$NON-NLS-1$
        text.add(headerLabel(Messages.getString("WelcomeScreen.subtitle"), Font.PLAIN, 3, Color.WHITE)); //$NON-NLS-1$
        text.add(headerLabel(Messages.getString("WelcomeScreen.unofficial"), Font.PLAIN, 0, new Color(0xCFE6DA))); //$NON-NLS-1$
        header.add(text, BorderLayout.CENTER);
        return header;
    }

    private static JLabel headerLabel(String text, int style, int extraSize, Color colour) {
        JLabel label = new JLabel(text);
        Font f = label.getFont();
        label.setFont(f.deriveFont(style, f.getSize2D() + extraSize));
        label.setForeground(colour);
        return label;
    }

    public void showWelcomeDialog(Component dialogOwner) {
        final JDialog d = SPSUtils.makeOwnedDialog(dialogOwner, Messages.getString("WelcomeScreen.welcomeScreenTitle")); //$NON-NLS-1$
        d.setLayout(new BorderLayout(0, 12));
        d.add(createHeader(), BorderLayout.NORTH);
        
        HTMLEditorKit htmlKit = new HTMLEditorKit();
        final JEditorPane htmlComponent = new JEditorPane();
        htmlComponent.setEditorKit(htmlKit);
        htmlComponent.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, Boolean.TRUE);
        htmlComponent.setText(createHTML());
        htmlComponent.setEditable(false);
        htmlComponent.setOpaque(false);
        htmlComponent.setBorder(BorderFactory.createEmptyBorder(12, 28, 4, 28));
        
        /** Jump to the URL (in the user's configured browser)
         * when a link is clicked.
         */
        htmlComponent.addHyperlinkListener(new HyperlinkListener() {
            public void hyperlinkUpdate(HyperlinkEvent evt) {
                if (evt.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
                    URL url = evt.getURL();
                    try {
                        BrowserUtil.launch(url.toString());
                    } catch (IOException e1) {
                        throw new RuntimeException(Messages.getString("WelcomeScreen.unexpectedError"), e1); //$NON-NLS-1$
                    }
                }
            }
        });
        d.add(htmlComponent, BorderLayout.CENTER);
        
        showPrefsAgain = new JCheckBox(Messages.getString("WelcomeScreen.showWelcomeInFuture")); //$NON-NLS-1$
        showPrefsAgain.setSelected(true);

        JButton closeButton = new JButton(Messages.getString("WelcomeScreen.closeButton")); //$NON-NLS-1$
        ActionListener closeListener = new ActionListener() {
            public void actionPerformed(ActionEvent e) {
                context.getUserSettings().getSwingSettings().setBoolean(
                        ArchitectSwingUserSettings.SHOW_WELCOMESCREEN,
                        showPrefsAgain.isSelected());
                d.dispose();
            }
        };
        closeButton.addActionListener(closeListener);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING, 8, 0));
        if (dialogOwner instanceof ArchitectFrame) {
            final Action openAction = ((ArchitectFrame) dialogOwner).getOpenProjectAction();
            JButton openButton = new JButton(Messages.getString("WelcomeScreen.openProject")); //$NON-NLS-1$
            openButton.addActionListener(closeListener);
            openButton.addActionListener(new ActionListener() {
                public void actionPerformed(final ActionEvent e) {
                    SwingUtilities.invokeLater(new Runnable() {
                        public void run() {
                            openAction.actionPerformed(e);
                        }
                    });
                }
            });
            buttons.add(openButton);
        }
        buttons.add(closeButton);

        JPanel bottomPanel = new JPanel();
        bottomPanel.setLayout(new BorderLayout());
        bottomPanel.setBorder(BorderFactory.createEmptyBorder(12, 24, 16, 20));
        bottomPanel.add(showPrefsAgain, BorderLayout.WEST);
        bottomPanel.add(buttons, BorderLayout.EAST);
        d.add(bottomPanel, BorderLayout.SOUTH);

        d.getRootPane().setDefaultButton(closeButton);
        d.pack();
        
        d.setSize(Math.max(d.getWidth(), 620), d.getHeight());
        
        d.setLocationRelativeTo(dialogOwner);
        d.setVisible(true);
    }
}
