package asm;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class AsmSyntaxHighlighter {

    private static final Pattern LINE_INDEX = Pattern.compile("^(\\d{4}:)", Pattern.MULTILINE);
    private static final Pattern LABEL = Pattern.compile("\\b(L\\d+):");
    private static final Pattern OPCODE = Pattern.compile("\\b([A-Z_]+)\\b");
    private static final Pattern LDC_STRING = Pattern.compile("\"([^\"]*)\"|\\bentered\\s+\\w+\\b");

    private AsmSyntaxHighlighter() {
    }

    public static void applyHighlight(JTextPane pane) {
        StyledDocument doc = pane.getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }

        SimpleAttributeSet defaultAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(defaultAttr, Color.BLACK);
        StyleConstants.setFontFamily(defaultAttr, Font.MONOSPACED);
        StyleConstants.setFontSize(defaultAttr, 12);
        doc.setCharacterAttributes(0, text.length(), defaultAttr, true);

        SimpleAttributeSet idxAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(idxAttr, new Color(120, 120, 120));
        StyleConstants.setBold(idxAttr, true);

        SimpleAttributeSet labelAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(labelAttr, new Color(0, 120, 0));

        SimpleAttributeSet opcodeAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(opcodeAttr, new Color(0, 0, 160));
        StyleConstants.setBold(opcodeAttr, true);

        SimpleAttributeSet strAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(strAttr, new Color(0, 128, 128));
        StyleConstants.setItalic(strAttr, true);

        Matcher m = LINE_INDEX.matcher(text);
        while (m.find()) doc.setCharacterAttributes(m.start(1), m.end(1) - m.start(1), idxAttr, false);

        m = LABEL.matcher(text);
        while (m.find()) doc.setCharacterAttributes(m.start(1), m.end(1) - m.start(1), labelAttr, false);

        m = OPCODE.matcher(text);
        while (m.find()) {
            String token = m.group(1);
            if (token.matches("\\d{4}")) continue;
            if (token.startsWith("L")) continue;
            doc.setCharacterAttributes(m.start(1), m.end(1) - m.start(1), opcodeAttr, false);
        }

        m = LDC_STRING.matcher(text);
        while (m.find()) doc.setCharacterAttributes(m.start(), m.end() - m.start(), strAttr, false);
    }

    public static void highlightDiffLines(JTextPane pane, List<Integer> diffLineIndices) {
        StyledDocument doc = pane.getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }
        SimpleAttributeSet diffAttr = new SimpleAttributeSet();
        StyleConstants.setBackground(diffAttr, new Color(255, 250, 200));

        int pos = 0;
        int lineNo = 0;
        String[] lines = text.split("\n", -1);
        for (String line : lines) {
            int len = line.length();
            if (diffLineIndices.contains(lineNo)) {
                doc.setCharacterAttributes(pos, len, diffAttr, false);
            }
            pos += len + 1;
            lineNo++;
        }
    }
}