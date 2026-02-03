package main;

import asm.*;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * AsmSwingEditor
 *
 * <p>
 * Swing ベースの簡易 ASM バイトコードエディタ／ビューアのプロトタイプ。
 * このクラスは以下の機能を提供します:
 * <ul>
 *   <li>.class ファイルの読み込み</li>
 *   <li>メソッド一覧の表示</li>
 *   <li>選択メソッドの逆アセンブル表示（安定化されたラベルと命令インデックス付き）</li>
 *   <li>簡易プローブ（System.out.println）挿入</li>
 *   <li>編集差分の検出と表示（命令インデックス単位）</li>
 *   <li>変更後の ClassNode をバイト配列にしてファイル出力（再アセンブル）</li>
 * </ul>
 * </p>
 *
 * <p>
 * 注意:
 * <ul>
 *   <li>逆アセンブル表示は {@link AsmDisplayUtil} を利用して安定化（ラベル連番化）しています。</li>
 *   <li>テキスト編集を直接バイトコードに反映する機能は限定的です。自由編集は危険なので限定操作（Probe 挿入など）を推奨します。</li>
 * </ul>
 * </p>
 */

public class AsmSwingEditor extends JFrame {

    /**
     * メソッド一覧モデル（JList にバインド）
     */
    private final DefaultListModel<MethodNode> methodListModel = new DefaultListModel<>();
    /**
     * メソッド一覧表示コンポーネント
     */
    private final JList<MethodNode> methodJList = new JList<>(methodListModel);
    /**
     * 逆アセンブル表示・編集用テキストペイン（等幅フォント）
     */
    private final JTextPane asmEditorPane = new JTextPane();
    /**
     * 差分表示用テキストペイン（下部）
     */
    private final JTextPane diffPane = new JTextPane();

    // 表示・編集用の内部モデル
    /**
     * 逆アセンブル結果（行リスト・index->Insn マップ・ラベル名マップを含む）
     */
    private AsmDisplayUtil.DisassembledMethod disassembledMethod;
    /**
     * 表示行と編集テキストを管理する簡易モデル
     */
    private AssemblyModel assemblyModel;

    // 読み込んだクラス情報
    private ClassNode loadedClassNode;
    private MethodNode selectedMethodNode;
    private byte[] loadedClassBytes;
    private Path loadedClassPath;

    /**
     * デフォルトコンストラクタ。
     * ウィンドウタイトルを設定し、UI を初期化します。
     */
    public AsmSwingEditor() {
        super("AsmStudio - Swing Prototype");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(1000, 700);
        initUI();
    }

    /**
     * UI コンポーネントを構築してイベントハンドラを登録します。
     * - 左ペイン: メソッド一覧
     * - 中央: 逆アセンブルエディタ（上）と差分（下）
     * - ツールバー: ファイル読み込み、逆アセンブル、Probe 挿入、差分表示、再アセンブル
     */
    private void initUI() {
        // 左ペイン（メソッド一覧）
        JPanel left = new JPanel(new BorderLayout());
        left.setBorder(new EmptyBorder(6, 6, 6, 6));
        methodJList.setCellRenderer((list, value, index, isSelected, cellHasFocus) -> {
            // メソッド名とシグネチャを表示する簡易レンダラ
            JLabel label = new JLabel(value.name + " " + value.desc);
            if (isSelected) label.setBackground(list.getSelectionBackground());
            label.setOpaque(true);
            return label;
        });
        left.add(new JLabel("Methods"), BorderLayout.NORTH);
        left.add(new JScrollPane(methodJList), BorderLayout.CENTER);

        // 中央ペイン（エディタ + 差分）
        JPanel center = new JPanel(new BorderLayout());
        center.setBorder(new EmptyBorder(6, 6, 6, 6));
        asmEditorPane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        diffPane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JSplitPane vert = new JSplitPane(JSplitPane.VERTICAL_SPLIT,
                new JScrollPane(asmEditorPane), new JScrollPane(diffPane));
        vert.setResizeWeight(0.7);
        center.add(vert, BorderLayout.CENTER);

        // ツールバー（操作ボタン）
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton openClassButton = new JButton("Open .class");
        JButton disassembleButton = new JButton("Disassemble");
        JButton insertProbeButton = new JButton("Insert Probe");
        JButton showDiffButton = new JButton("Show Diff");
        JButton reassembleButton = new JButton("Reassemble");

        // ツールチップで役割を明示
        openClassButton.setToolTipText("Select a .class file to load");
        disassembleButton.setToolTipText("Disassemble the selected method and show in editor");
        insertProbeButton.setToolTipText("Insert a println probe at the start of the selected method");
        showDiffButton.setToolTipText("Show line-by-line diff between original and edited text");
        reassembleButton.setToolTipText("Reassemble the modified ClassNode and write a .class file");

        toolbar.add(openClassButton);
        toolbar.add(disassembleButton);
        toolbar.add(insertProbeButton);
        toolbar.add(showDiffButton);
        toolbar.add(reassembleButton);
        center.add(toolbar, BorderLayout.NORTH);

        // メイン分割レイアウトをセット
        JSplitPane main = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, center);
        main.setResizeWeight(0.25);
        getContentPane().add(main);

        // イベントハンドラ登録
        openClassButton.addActionListener(this::onOpenClass);
        disassembleButton.addActionListener(e -> onDisassembleMethod());
        methodJList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) onMethodSelectionChanged();
        });
        insertProbeButton.addActionListener(e -> onInsertProbeIntoMethod());
        showDiffButton.addActionListener(e -> onShowDiffClicked());
        reassembleButton.addActionListener(e -> onReassembleClass());
    }

    /**
     * Open .class ファイルを選択して読み込む。
     *
     * <p>処理の流れ:
     * <ol>
     *   <li>ファイル選択ダイアログを表示</li>
     *   <li>選択されたファイルをバイト配列として読み込み</li>
     *   <li>ASM を使って ClassNode にパース</li>
     *   <li>メソッド一覧を UI に反映</li>
     * </ol>
     * </p>
     *
     * @param e アクションイベント（ボタン押下）
     */
    private void onOpenClass(ActionEvent e) {
        JFileChooser fc = new JFileChooser();
        int result = fc.showOpenDialog(this);
        if (result != JFileChooser.APPROVE_OPTION) return;
        Path path = fc.getSelectedFile().toPath();
        try {
            // AsmUtils はプロジェクト内のユーティリティ（ファイル読み込み・パース等を提供）
            loadedClassBytes = AsmUtils.readClassFromFile(path);
            loadedClassNode = AsmUtils.parseClassNode(loadedClassBytes);
            loadedClassPath = path;
            populateMethodList(loadedClassNode);
            JOptionPane.showMessageDialog(this, "Loaded: " + path);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "読み込み失敗: " + ex.getMessage());
        }
    }

    /**
     * ClassNode からメソッド一覧を JList に反映する。
     *
     * @param classNode 読み込んだ ClassNode
     */
    private void populateMethodList(ClassNode classNode) {
        methodListModel.clear();
        for (Object o : classNode.methods) {
            methodListModel.addElement((MethodNode) o);
        }
    }

    /**
     * 選択メソッドを逆アセンブルしてエディタに表示する。
     *
     * <p>このメソッドは以下を行います:
     * <ul>
     *   <li>選択メソッドを {@link AsmDisplayUtil#disassembleMethodStable(MethodNode)} で逆アセンブル</li>
     *   <li>表示用モデル {@link AssemblyModel} を初期化</li>
     *   <li>エディタにテキストをセットし、精密ハイライトを適用</li>
     * </ul>
     * </p>
     */
    private void onDisassembleMethod() {
        if (loadedClassNode == null) {
            JOptionPane.showMessageDialog(this, "クラスを先に読み込んでください。");
            return;
        }
        MethodNode sel = methodJList.getSelectedValue();
        if (sel == null) {
            JOptionPane.showMessageDialog(this, "メソッドを選択してください。");
            return;
        }

        // 逆アセンブルして内部モデルを作成
        disassembledMethod = AsmDisplayUtil.disassembleMethodStable(sel);
        assemblyModel = new AssemblyModel(disassembledMethod.lines);

        // テキスト表示とハイライト
        String text = String.join("\n", disassembledMethod.lines);
        asmEditorPane.setText(text);
        AsmSyntaxHighlighterPrecise.applyHighlight(asmEditorPane, disassembledMethod);

        // 差分ペインをクリア
        diffPane.setText("");
        selectedMethodNode = sel;
    }

    /**
     * メソッド選択が変わったときの処理。
     *
     * <p>既存の編集内容があれば保存（モデルに反映）し、新しいメソッドを逆アセンブルして表示します。</p>
     */
    private void onMethodSelectionChanged() {
        // 既存の編集内容をモデルに反映（モデルが存在する場合のみ）
        if (assemblyModel != null) {
            assemblyModel.setEditedText(asmEditorPane.getText());
        }

        MethodNode sel = methodJList.getSelectedValue();
        if (sel == null || loadedClassNode == null) return;

        // 新しいメソッドを逆アセンブルしてモデルを再初期化
        disassembledMethod = AsmDisplayUtil.disassembleMethodStable(sel);
        assemblyModel = new AssemblyModel(disassembledMethod.lines);

        // 表示更新とハイライト
        String text = String.join("\n", disassembledMethod.lines);
        asmEditorPane.setText(text);
        AsmSyntaxHighlighterPrecise.applyHighlight(asmEditorPane, disassembledMethod);

        selectedMethodNode = sel;
    }

    /**
     * 選択メソッドの先頭に println プローブを挿入する（簡易操作）。
     *
     * <p>注意点:
     * <ul>
     *   <li>挿入後は命令列が変わるため再逆アセンブルして表示を更新します。</li>
     *   <li>プローブは短いログ出力のみを行うようにし、制御フローを変えないことを推奨します。</li>
     * </ul>
     * </p>
     */
    private void onInsertProbeIntoMethod() {
        if (selectedMethodNode == null) {
            JOptionPane.showMessageDialog(this, "編集対象のメソッドを選択してください。");
            return;
        }

        // AsmUtils.insertProbeIntoMethod は MethodNode に対して GETSTATIC/LDC/INVOKEVIRTUAL を挿入するユーティリティ
        AsmUtils.insertProbeIntoMethod(selectedMethodNode, "entered " + selectedMethodNode.name);

        // 挿入後は再逆アセンブルして表示を更新
        disassembledMethod = AsmDisplayUtil.disassembleMethodStable(selectedMethodNode);
        assemblyModel = new AssemblyModel(disassembledMethod.lines);
        String text = String.join("\n", disassembledMethod.lines);
        asmEditorPane.setText(text);
        AsmSyntaxHighlighterPrecise.applyHighlight(asmEditorPane, disassembledMethod);

        JOptionPane.showMessageDialog(this, "Probe inserted into method: " + selectedMethodNode.name);
    }

    /**
     * エディタの編集内容をモデルに反映し、差分を下部ペインに表示する。
     *
     * <p>差分は命令インデックス単位で検出します（行頭のインデックスを基準）。</p>
     */
    private void onShowDiffClicked() {
        if (assemblyModel == null || disassembledMethod == null) {
            JOptionPane.showMessageDialog(this, "先に逆アセンブルしてください。");
            return;
        }

        // 編集テキストをモデルに反映して差分インデックスを取得
        assemblyModel.setEditedText(asmEditorPane.getText());
        List<Integer> diffs = assemblyModel.computeDiffLineIndices();

        // diffPane に差分の簡易リストを表示（変更行のみ）
        StyledDocument doc = diffPane.getStyledDocument();
        diffPane.setText("");
        SimpleAttributeSet normal = new SimpleAttributeSet();
        StyleConstants.setForeground(normal, Color.BLACK);
        SimpleAttributeSet changed = new SimpleAttributeSet();
        StyleConstants.setBackground(changed, new Color(255, 250, 200));

        List<String> orig = assemblyModel.getOriginalLines();
        List<String> edited = assemblyModel.getEditedLines();
        int n = Math.max(orig.size(), edited.size());
        for (int i = 0; i < n; i++) {
            String a = i < orig.size() ? orig.get(i) : "";
            String b = i < edited.size() ? edited.get(i) : "";
            try {
                if (!a.equals(b)) {
                    doc.insertString(doc.getLength(), String.format("%04d: %s%n", i, b), changed);
                } else {
                    doc.insertString(doc.getLength(), String.format("%04d: %s%n", i, b), normal);
                }
            } catch (BadLocationException ex) {
                ex.printStackTrace();
            }
        }

        // エディタ上にも精密ハイライトを再適用し、差分行の背景を付ける（必要なら）
        AsmSyntaxHighlighterPrecise.applyHighlight(asmEditorPane, disassembledMethod);
        AsmSyntaxHighlighter.highlightDiffLines(asmEditorPane, diffs);

        JOptionPane.showMessageDialog(this, "差分表示を更新しました。変更行はハイライトされています。");
    }

    /**
     * ClassNode をバイト配列に変換してファイルに書き出す（再アセンブル）。
     *
     * <p>出力は既存ファイルを上書きせず、同ディレクトリに "*-ui-modified.class" として保存します。</p>
     */

    private void onReassembleClass() {
        if (loadedClassNode == null) {
            JOptionPane.showMessageDialog(this, "クラスを読み込んでください。");
            return;
        }
        try {
            // AsmUtils.toByteArray は ClassNode をバイト配列に変換するユーティリティ
            byte[] out = AsmUtils.toByteArray(loadedClassNode);
            Path outPath;
            if (loadedClassPath != null) {
                String base = loadedClassPath.getFileName().toString();
                outPath = loadedClassPath.getParent().resolve(base.replaceAll("\\.class$", "") + "-ui-modified.class");
            } else {
                outPath = Path.of("ui-modified.class");
            }
            java.nio.file.Files.write(outPath, out);
            JOptionPane.showMessageDialog(this, "Reassembled: " + outPath.toAbsolutePath());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "書き出し失敗: " + ex.getMessage());
        }
    }
}