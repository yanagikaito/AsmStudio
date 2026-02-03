package asm;

import org.objectweb.asm.tree.*;

import javax.swing.*;
import javax.swing.text.*;
import java.awt.*;
import java.util.Map;

/**
 * 命令ノード（indexToInsn）を使って命令単位で正確に色付けするハイライタ
 */

public final class AsmSyntaxHighlighterPrecise {

    private AsmSyntaxHighlighterPrecise() {
    }

    /**
     * disassembledMethod の lines を既に asmEditorPane にセット済みであることを前提に、
     * indexToInsn を使って命令単位でスタイルを適用する。
     */

    public static void applyHighlight(JTextPane asmEditorPane, AsmDisplayUtil.DisassembledMethod disassembledMethod) {
        StyledDocument doc = asmEditorPane.getStyledDocument();
        String text;
        try {
            text = doc.getText(0, doc.getLength());
        } catch (BadLocationException e) {
            return;
        }

        // デフォルト属性
        SimpleAttributeSet defaultAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(defaultAttr, Color.BLACK);
        StyleConstants.setFontFamily(defaultAttr, Font.MONOSPACED);
        StyleConstants.setFontSize(defaultAttr, 12);
        doc.setCharacterAttributes(0, text.length(), defaultAttr, true);

        // スタイル定義
        SimpleAttributeSet idxAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(idxAttr, new Color(120, 120, 120));
        StyleConstants.setBold(idxAttr, true);

        SimpleAttributeSet labelAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(labelAttr, new Color(0, 120, 0));
        StyleConstants.setBold(labelAttr, true);

        SimpleAttributeSet opcodeAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(opcodeAttr, new Color(0, 0, 160));
        StyleConstants.setBold(opcodeAttr, true);

        SimpleAttributeSet methodAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(methodAttr, new Color(128, 0, 128));

        SimpleAttributeSet fieldAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(fieldAttr, new Color(160, 80, 0));

        SimpleAttributeSet strAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(strAttr, new Color(0, 128, 128));
        StyleConstants.setItalic(strAttr, true);

        SimpleAttributeSet commentAttr = new SimpleAttributeSet();
        StyleConstants.setForeground(commentAttr, new Color(100, 100, 100));
        StyleConstants.setItalic(commentAttr, true);

        // 行ごとのオフセットを計算
        String[] lines = text.split("\n", -1);
        int pos = 0;
        Map<Integer, AbstractInsnNode> indexToInsn = disassembledMethod.indexToInsn;
        Map<LabelNode, String> labelNames = disassembledMethod.labelNames;

        for (int lineIndex = 0; lineIndex < lines.length; lineIndex++) {
            String line = lines[lineIndex];
            int lineLen = line.length();

            // 行頭インデックス（例 "0000:"）があるなら着色
            if (line.matches("^\\d{4}:.*")) {
                int colonPos = line.indexOf(':');
                if (colonPos >= 0) {
                    // "0000:" 部分
                    doc.setCharacterAttributes(pos, colonPos + 1, idxAttr, false);
                }
            }

            // indexToInsn に命令ノードがあるか確認
            AbstractInsnNode insn = indexToInsn.get(lineIndex);
            if (insn != null) {
                // 命令名（opcode）を行内で探して着色
                String opcodeName = AsmDisplayUtil.opcodeNameForPublic(insn.getOpcode());
                if (opcodeName != null) {
                    int opPos = indexOfToken(line, opcodeName);
                    if (opPos >= 0) {
                        doc.setCharacterAttributes(pos + opPos, opcodeName.length(), opcodeAttr, false);
                    }
                }

                // ノード種別ごとの詳細着色
                if (insn instanceof LabelNode) {
                    // ラベル行全体をラベル色に
                    doc.setCharacterAttributes(pos, lineLen, labelAttr, false);
                } else if (insn instanceof MethodInsnNode) {
                    MethodInsnNode m = (MethodInsnNode) insn;
                    // owner.name を探して着色（owner + '.' + name）
                    String ownerDotName = m.owner + "." + m.name;
                    int p = indexOfToken(line, ownerDotName);
                    if (p >= 0) doc.setCharacterAttributes(pos + p, ownerDotName.length(), methodAttr, false);
                    // 引数/戻り値のシグネチャは残す（必要なら別スタイル）
                } else if (insn instanceof FieldInsnNode) {
                    FieldInsnNode f = (FieldInsnNode) insn;
                    String fieldRef = f.owner + "." + f.name + " :" + f.desc;
                    int p = indexOfToken(line, fieldRef);
                    if (p >= 0) doc.setCharacterAttributes(pos + p, fieldRef.length(), fieldAttr, false);
                } else if (insn instanceof LdcInsnNode) {
                    LdcInsnNode l = (LdcInsnNode) insn;
                    String lit = String.valueOf(l.cst);
                    int p = indexOfToken(line, lit);
                    if (p >= 0) doc.setCharacterAttributes(pos + p, lit.length(), strAttr, false);
                } else if (insn instanceof TypeInsnNode) {
                    TypeInsnNode t = (TypeInsnNode) insn;
                    String desc = t.desc;
                    int p = indexOfToken(line, desc);
                    if (p >= 0) doc.setCharacterAttributes(pos + p, desc.length(), methodAttr, false);
                } else if (insn instanceof FrameNode) {
                    // FRAME はコメント風に薄く表示
                    doc.setCharacterAttributes(pos, lineLen, commentAttr, false);
                } else if (insn instanceof IincInsnNode) {
                    // var/inc 部分を強調（行内に "var=" 等がある場合）
                    String token = "var=" + ((IincInsnNode) insn).var;
                    int p = indexOfToken(line, token);
                    if (p >= 0) doc.setCharacterAttributes(pos + p, token.length(), opcodeAttr, false);
                }
            } else {
                // indexToInsn にない行（LineNumberNode や注記）はコメント色に
                if (line.trim().startsWith("LineNumberNode") || line.trim().startsWith("V") || line.trim().startsWith("ACC_") || line.trim().startsWith("H_")) {
                    doc.setCharacterAttributes(pos, lineLen, commentAttr, false);
                } else {
                    // それ以外は簡易に opcode の大文字トークンを着色
                    // 既に opcodeAttr を適用している可能性があるため、ここは補助的
                    for (String token : new String[]{"ALOAD", "ASTORE", "INVOKEVIRTUAL", "INVOKESPECIAL", "INVOKESTATIC", "NEW", "DUP", "RETURN", "AASTORE", "IMUL", "IINC"}) {
                        int p = indexOfToken(line, token);
                        if (p >= 0) doc.setCharacterAttributes(pos + p, token.length(), opcodeAttr, false);
                    }
                }
            }

            pos += lineLen + 1; // 改行分を加算
        }
    }

    // 行内でトークンを単語境界で検索（簡易）
    private static int indexOfToken(String line, String token) {
        if (token == null || token.isEmpty()) return -1;
        int idx = line.indexOf(token);
        if (idx < 0) return -1;
        // 簡易チェック：前後が英数字/記号で繋がっている場合は除外しない（必要なら厳密化）
        return idx;
    }
}