package asm;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * ASM ユーティリティ：読み込み、逆アセンブル（行列生成）、再アセンブル補助
 */

public class AsmUtils {

    public static byte[] readClassFromFile(Path p) throws IOException {
        return Files.readAllBytes(p);
    }

    public static ClassNode parseClassNode(byte[] classBytes) {
        ClassNode cn = new ClassNode();
        ClassReader cr = new ClassReader(classBytes);
        cr.accept(cn, 0);
        return cn;
    }

    // opcode 名をリフレクションで逆引きする軽量実装（asm-util に依存しない）
    private static String opcodeName(int opcode) {
        if (opcode < 0) return "NOOP";
        try {
            // Opcodes クラスのフィールドを走査して最初に見つけた名前を返す
            for (java.lang.reflect.Field f : Opcodes.class.getFields()) {
                if (f.getType() == int.class) {
                    int val = f.getInt(null);
                    if (val == opcode) return f.getName();
                }
            }
        } catch (IllegalAccessException ignored) {
        }
        return "OP_" + opcode;
    }

    public static String insnToString(MethodNode method, AbstractInsnNode insn) {
        int op = insn.getOpcode();
        String opname = opcodeName(op);

        if (insn instanceof InsnNode) {
            return opname;
        } else if (insn instanceof MethodInsnNode) {
            MethodInsnNode m = (MethodInsnNode) insn;
            return opname + " " + m.owner + "." + m.name + m.desc;
        } else if (insn instanceof FieldInsnNode) {
            FieldInsnNode f = (FieldInsnNode) insn;
            return opname + " " + f.owner + "." + f.name + " :" + f.desc;
        } else if (insn instanceof LdcInsnNode) {
            return "LDC " + ((LdcInsnNode) insn).cst;
        } else if (insn instanceof IntInsnNode) {
            return opname + " " + ((IntInsnNode) insn).operand;
        } else if (insn instanceof JumpInsnNode) {
            JumpInsnNode j = (JumpInsnNode) insn;
            String label = j.label != null ? j.label.getLabel().toString() : "Label";
            return opname + " " + label;
        } else if (insn instanceof LabelNode) {
            return ((LabelNode) insn).getLabel().toString() + ":";
        } else if (insn instanceof FrameNode) {
            return "FRAME";
        } else if (insn instanceof LineNumberNode) {
            return "LINE " + ((LineNumberNode) insn).line;
        } else {
            return opname + " (" + insn.getClass().getSimpleName() + ")";
        }
    }

    /**
     * 編集済みの行テキストを MethodNode に反映する簡易ロジック。
     * ここでは「先頭に println を挿入する」操作のみをサポートする例として実装。
     */

    public static void insertProbeIntoMethod(MethodNode target, String message) {
        InsnList probe = new InsnList();
        probe.add(new FieldInsnNode(Opcodes.GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;"));
        probe.add(new LdcInsnNode(message));
        probe.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/io/PrintStream", "println", "(Ljava/lang/String;)V", false));
        target.instructions.insert(probe);
    }

    /**
     * ClassNode -> byte[] に変換（再アセンブル）
     */
    public static byte[] toByteArray(ClassNode cn) {
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cn.accept(cw);
        return cw.toByteArray();
    }
}