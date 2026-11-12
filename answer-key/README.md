# Answer key

`ANSWERS.md.enc` contains the root cause, location and fix for each ticket in `docs/issues/`.
It is base64-encoded so you don't read it by accident.

Only decode it once you've finished your own investigation and RCA:

```bash
base64 -d answer-key/ANSWERS.md.enc > /tmp/ANSWERS.md
```
