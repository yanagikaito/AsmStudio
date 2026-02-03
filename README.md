# AsmStudio

AsmStudio は Java バイトコード（.class）を逆アセンブルして閲覧・簡易編集（probe 挿入など）できるデスクトップ向けプロトタイプです。

## 機能
- .class ファイルの読み込みとメソッド一覧表示
- 逆アセンブル表示（ラベル連番化・命令インデックス付き）
- 命令単位のシンタックスハイライト
- Probe（`System.out.println`）の挿入による簡易デバッグ
- 編集差分の検出とハイライト
- 変更を別名で再アセンブルして出力

## 開発環境
- Java 11 以上
- ASM ライブラリ（プロジェクトの `lib` またはビルドツールで管理）
- ビルド: `javac` または IDE（IntelliJ/Eclipse）

## 使い方
1. リポジトリをクローンしてビルドする  
2. アプリを起動し、Open .class で対象ファイルを読み込む  
3. メソッドを選択して Disassemble を実行  
4. 必要に応じて Insert Probe → Reassemble で動作確認

## 貢献
プルリクエスト歓迎。Issue を立ててから作業してください。


# AsmStudio
- AsmStudio is a desktop prototype tool for viewing and lightly editing Java bytecode (.class) by disassembling it and providing simple editing features such as probe insertion.

## Features
- Load .class files and display a list of methods

- Disassembled view with stabilized labels and instruction indices

- Instruction-level syntax highlighting

- Simple debugging via probe insertion (System.out.println)

- Detection and highlighting of edit diffs

- Reassemble changes and write output under a different filename

## Development Environment
- Java 11 or newer

- ASM library (managed via the project lib folder or a build tool)

- Build: javac or an IDE (IntelliJ / Eclipse)

## Usage
- Clone the repository and build the project.

- Launch the application and use Open .class to load a target file.

- Select a method and click Disassemble.

- If needed, use Insert Probe → Reassemble to test runtime behavior.

## Contributing
- Pull requests are welcome. Please open an issue before starting substantial work.
