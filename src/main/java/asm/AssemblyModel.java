package asm;

import java.util.ArrayList;
import java.util.List;

/**
 * 表示行（インデックス付き）と編集テキストを管理し、
 * 命令インデックス単位で差分を計算する簡易モデル。
 */

public class AssemblyModel {

    private final List<String> originalLines;
    private List<String> editedLines;

    public AssemblyModel(List<String> originalLines) {
        this.originalLines = new ArrayList<>(originalLines);
        this.editedLines = new ArrayList<>(originalLines);
    }

    public List<String> getOriginalLines() {
        return new ArrayList<>(originalLines);
    }

    public List<String> getEditedLines() {
        return new ArrayList<>(editedLines);
    }

    public void setEditedText(String editedText) {
        // 改行で分割して editedLines を更新（行頭インデックスはユーザーが壊していない前提）
        String[] arr = editedText.split("\n", -1);
        editedLines = new ArrayList<>();
        for (String s : arr) editedLines.add(s.replaceAll("\r$", "")); // CRLF 対応
    }

    /**
     * 命令インデックス（行番号）単位で差分の行インデックスを返す。
     * 返り値は変更がある行のインデックスリスト（0-based）。
     */

    public List<Integer> computeDiffLineIndices() {
        List<Integer> diffs = new ArrayList<>();
        int n = Math.max(originalLines.size(), editedLines.size());
        for (int i = 0; i < n; i++) {
            String a = i < originalLines.size() ? originalLines.get(i) : "";
            String b = i < editedLines.size() ? editedLines.get(i) : "";
            if (!a.equals(b)) diffs.add(i);
        }
        return diffs;
    }
}