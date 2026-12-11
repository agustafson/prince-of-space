# VS Code extension — Prince of Space

Formats Java by running the **`prince-of-space-cli`** shadow JAR (`--stdin` / `--java-version`).

**Prerequisites:** Node.js **22 or newer** (see `package.json` `engines` and `.nvmrc`). Older Node versions cannot run the TypeScript 7 compiler used for `npm run compile`.

## Setup

1. Build the CLI from the repository root:

   ```bash
   ./gradlew :cli:shadowJar
   ```

2. In this directory:

   ```bash
   npm install
   npm run compile
   ```

3. Open **Run and Debug** in VS Code and launch **Extension Development Host**, or package with [vsce](https://github.com/microsoft/vscode-vsce).

## Installing and upgrading a released VSIX

GitHub Releases attach a VSIX for installation. New VSIX packages use the extension ID `space-format.prince-of-space`.

If you installed the previous VSIX ID, `agustafson.prince-of-space`, uninstall it before installing the new VSIX. Keeping both copies can cause duplicate formatter registrations and a command-registration failure. If your user or workspace settings set `editor.defaultFormatter` to `agustafson.prince-of-space`, change it to `space-format.prince-of-space`.

## Settings

| Setting | Default | Meaning |
|---------|---------|---------|
| `princeOfSpace.cliJar` | _(empty)_ | Absolute path to the shadow JAR. If empty, the extension searches each workspace folder for `modules/cli/build/libs/prince-of-space-cli-*.jar`. |
| `princeOfSpace.javaExecutable` | `java` | Java binary used to run the JAR. |
| `princeOfSpace.javaVersion` | `17` | Passed to `--java-version`. |

## Commands

- **Prince of Space: Format Document** — formats the active Java editor (same engine as the formatting provider).
