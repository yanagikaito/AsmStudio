package asm;

import org.objectweb.asm.tree.*;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MethodNode を安定して文字列化するユーティリティ
 * - LabelNode を L0, L1, ... に連番化
 * - 命令をインデックス付きで文字列化（行頭に 0000: を付与）
 */
public final class AsmDisplayUtil {

    public static final class DisassembledMethod {
        public final List<String> lines; // 表示行（"0000: ALOAD 1" など）
        public final Map<Integer, AbstractInsnNode> indexToInsn; // 行インデックス -> 命令ノード
        public final Map<LabelNode, String> labelNames; // LabelNode -> "L0"

        public DisassembledMethod(List<String> lines,
                                  Map<Integer, AbstractInsnNode> indexToInsn,
                                  Map<LabelNode, String> labelNames) {
            this.lines = Collections.unmodifiableList(lines);
            this.indexToInsn = Collections.unmodifiableMap(indexToInsn);
            this.labelNames = Collections.unmodifiableMap(labelNames);
        }
    }

    private AsmDisplayUtil() {
    }

    public static DisassembledMethod disassembleMethodStable(MethodNode method) {
        AbstractInsnNode[] arr = method.instructions.toArray();

        // ラベル連番化（IdentityHashMap を使って LabelNode の同一性を保持）
        Map<LabelNode, String> labelNames = new IdentityHashMap<>();
        AtomicInteger labelCounter = new AtomicInteger();
        for (AbstractInsnNode insn : arr) {
            if (insn instanceof LabelNode) {
                labelNames.computeIfAbsent((LabelNode) insn, k -> "L" + (labelCounter.getAndIncrement()));
            } else if (insn instanceof JumpInsnNode) {
                LabelNode target = ((JumpInsnNode) insn).label;
                labelNames.computeIfAbsent(target, k -> "L" + (labelCounter.getAndIncrement()));
            } else if (insn instanceof TableSwitchInsnNode) {
                TableSwitchInsnNode ts = (TableSwitchInsnNode) insn;
                labelNames.computeIfAbsent(ts.dflt, k -> "L" + (labelCounter.getAndIncrement()));
                for (LabelNode l : ts.labels)
                    labelNames.computeIfAbsent(l, k -> "L" + (labelCounter.getAndIncrement()));
            } else if (insn instanceof LookupSwitchInsnNode) {
                LookupSwitchInsnNode ls = (LookupSwitchInsnNode) insn;
                labelNames.computeIfAbsent(ls.dflt, k -> "L" + (labelCounter.getAndIncrement()));
                for (LabelNode l : ls.labels)
                    labelNames.computeIfAbsent(l, k -> "L" + (labelCounter.getAndIncrement()));
            }
        }

        List<String> lines = new ArrayList<>();
        Map<Integer, AbstractInsnNode> indexToInsn = new LinkedHashMap<>();
        int idx = 0;
        for (AbstractInsnNode insn : arr) {
            if (insn instanceof LabelNode) {
                String lname = labelNames.get(insn);
                lines.add(String.format("%04d: %s:", idx, lname));
                indexToInsn.put(idx, insn);
                idx++;
                continue;
            }
            String text = renderInsn(insn, labelNames);
            lines.add(String.format("%04d: %s", idx, text));
            indexToInsn.put(idx, insn);
            idx++;
        }
        return new DisassembledMethod(lines, indexToInsn, labelNames);
    }

    private static String renderInsn(AbstractInsnNode insn, Map<LabelNode, String> labelNames) {
        if (insn == null) return "null";
        int op = insn.getOpcode();
        if (insn instanceof InsnNode) {
            return opcodeName(op);
        } else if (insn instanceof VarInsnNode) {
            VarInsnNode v = (VarInsnNode) insn;
            return opcodeName(op) + " " + v.var;
        } else if (insn instanceof FieldInsnNode) {
            FieldInsnNode f = (FieldInsnNode) insn;
            return opcodeName(op) + " " + f.owner + "." + f.name + " :" + f.desc;
        } else if (insn instanceof MethodInsnNode) {
            MethodInsnNode m = (MethodInsnNode) insn;
            return opcodeName(op) + " " + m.owner + "." + m.name + m.desc;
        } else if (insn instanceof LdcInsnNode) {
            LdcInsnNode l = (LdcInsnNode) insn;
            return opcodeName(op) + " " + String.valueOf(l.cst);
        } else if (insn instanceof JumpInsnNode) {
            JumpInsnNode j = (JumpInsnNode) insn;
            String target = labelNames.get(j.label);
            return opcodeName(op) + " " + (target != null ? target : "L?");
        } else if (insn instanceof IntInsnNode) {
            IntInsnNode ii = (IntInsnNode) insn;
            return opcodeName(op) + " " + ii.operand;
        } else if (insn instanceof TypeInsnNode) {
            TypeInsnNode t = (TypeInsnNode) insn;
            return opcodeName(op) + " " + t.desc;
        } else if (insn instanceof TableSwitchInsnNode) {
            TableSwitchInsnNode ts = (TableSwitchInsnNode) insn;
            StringBuilder sb = new StringBuilder();
            sb.append(opcodeName(op)).append(" {");
            int k = ts.min;
            for (LabelNode l : ts.labels) {
                sb.append(k++).append("->").append(labelNames.getOrDefault(l, "L?")).append(", ");
            }
            sb.append("default->").append(labelNames.getOrDefault(ts.dflt, "L?")).append("}");
            return sb.toString();
        } else if (insn instanceof LookupSwitchInsnNode) {
            LookupSwitchInsnNode ls = (LookupSwitchInsnNode) insn;
            StringBuilder sb = new StringBuilder();
            sb.append(opcodeName(op)).append(" {");
            for (int i = 0; i < ls.keys.size(); i++) {
                sb.append(ls.keys.get(i)).append("->").append(labelNames.getOrDefault(ls.labels.get(i), "L?")).append(", ");
            }
            sb.append("default->").append(labelNames.getOrDefault(ls.dflt, "L?")).append("}");
            return sb.toString();
        } else if (insn instanceof FrameNode) {
            return "FRAME";
        } else if (insn instanceof IincInsnNode) {
            IincInsnNode ii = (IincInsnNode) insn;
            return opcodeName(op) + " var=" + ii.var + " inc=" + ii.incr;
        } else {
            return insn.getClass().getSimpleName() + " (op=" + op + ")";
        }
    }

    private static String opcodeName(int opcode) {
        if (opcode < 0) return "NONOP";
        try {
            for (java.lang.reflect.Field f : org.objectweb.asm.Opcodes.class.getFields()) {
                if (f.getType() == int.class && f.getInt(null) == opcode) return f.getName();
            }
        } catch (IllegalAccessException ignored) {
        }
        return "OP_" + opcode;
    }

    // public accessor for opcode name (reuse existing private logic)
    public static String opcodeNameForPublic(int opcode) {
        return opcodeName(opcode);
    }
}