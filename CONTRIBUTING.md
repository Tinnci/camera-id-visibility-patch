# Contributing

Keep contributions limited to scripts, docs, tests, and generic patch profiles.

Do not add:

- extracted system files
- patched binaries
- generated module zips
- application decompilation output
- device logs containing personal data

Run the local checks before opening a pull request:

```sh
bash -n scripts/*.sh
scripts/create-fixtures.sh
scripts/build-module.sh profiles/ci-fixture.conf
```

