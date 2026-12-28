# AGENTS.md

- Do not run any builds, tests, or scripts on the local machine unless the user explicitly gives permission.
- Run every build and test on the remote machine (`aws`) through `./dev` or over SSH.
- If the remote machine cannot be reached, stop and ask the user what to do. Do not fall back to the local machine.
- Copy `mutagen.yml.example` to ignored `mutagen.yml`, set `beta` to a local SSH alias and remote project path, then run `./dev setup` once.
- Use `./dev debug`, `./dev release`, `./dev test`, or `./dev all`; artifacts download under `build/remote-artifacts/`.
- Keep `local.properties`, `release.properties`, keystores (`*.jks`), and `mutagen.yml` untracked and out of sync; never commit secrets.
- Verify relevant changes with a real command on the remote machine and report failures or skipped checks clearly.
