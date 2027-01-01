[中文](CONTRIBUTING.md) | [English](CONTRIBUTING.en.md)

# Contributing

Thanks for your interest in `sheep-mods`.

## Before you start

- Open an issue before large changes, new mods, or packaging/release changes.
- Keep each pull request focused; do not mix unrelated refactors with fixes.
- Never commit game binaries, copyrighted game assets, release archives, private
  keys, or generated `target/` / `release/` directories. Release assets are
  published through GitHub Releases.

## Development

```bash
# FontFix: compile and run the unit/contract tests
cd font_chinese_fix
mvn test

# Build all reproducible release assets into ../release/ (ignored by git)
cd ..
bash scripts/package.sh --skip-tests
```

- Java sources target Java 8 bytecode (`--release 8`).
- Python tooling must stay compatible with Python 3.9+ and use the standard
  library only.
- Update the relevant documentation and notices when behavior, mod metadata, or
  third-party assets change.

## Third-party content

- FontFix bundles Noto fonts under the SIL Open Font License 1.1; keep the
  [third-party notices](font_chinese_fix/THIRD-PARTY-NOTICES.md) and license files
  intact.
- The Xuanxing translation pack is distributed under CC BY-NC-SA 4.0 with the
  original attribution in `zh-cn-xuanxing-v2.34/.meta/NOTICE.md`; do not remove
  the attribution or relicense it.
- Do not add code or assets that you do not have the right to distribute.

## Pull requests

- Describe what changed, why, and how it was tested.
- For FontFix changes run `mvn test`; for packaging changes run
  `bash scripts/package.sh` and verify `sha256sum -c *.sha256`.
- By contributing, you confirm your contribution may be distributed under the
  license of the component you modify.
