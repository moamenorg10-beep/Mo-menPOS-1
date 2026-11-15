#!/usr/bin/env bash
# Runs one Phase 3 step with Claude Code, verifies with the real build, retries with the failure log, commits and pushes on green.
# Usage: bash scripts/phase3/run_step.sh scripts/phase3/steps/01-xxx.md [max_attempts] [budget_usd_per_attempt] [model]
set -Eeuo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/../.."

# سر فارغ يجب ألا يعطّل الآخر: احذف المتغيرات الفارغة (مفتاح API أو توكن الاشتراك).
[[ -n "${ANTHROPIC_API_KEY:-}" ]] || unset ANTHROPIC_API_KEY
[[ -n "${CLAUDE_CODE_OAUTH_TOKEN:-}" ]] || unset CLAUDE_CODE_OAUTH_TOKEN

STEP_FILE="$1"
MAX_ATTEMPTS="${2:-6}"
BUDGET="${3:-25}"
MODEL="${4:-opus}"
MAX_TURNS="${PHASE3_MAX_TURNS:-250}"
DEADLINE_SECONDS="${PHASE3_DEADLINE_SECONDS:-19200}" # 5h20m: stay below the 6h job limit
NAME="$(basename "$STEP_FILE" .md)"
LOG_DIR="build/phase3"
mkdir -p "$LOG_DIR"

ALLOWED='Read,Edit,Write,Glob,Grep,Bash(./gradlew:*),Bash(bash scripts/phase3/verify.sh),Bash(python3 scripts/:*),Bash(git status:*),Bash(git diff:*),Bash(git log:*),Bash(git mv:*),Bash(git rm:*),Bash(mkdir:*),Bash(ls:*),Bash(wc:*),Bash(grep:*),Bash(find:*),Bash(sed:*),Bash(awk:*)'

BASE_PROMPT="$(cat scripts/phase3/rules.md; echo; echo '---'; echo; cat "$STEP_FILE")"
FEEDBACK=""
SECONDS=0

for ((attempt = 1; attempt <= MAX_ATTEMPTS; attempt++)); do
  if ((SECONDS > DEADLINE_SECONDS)); then
    echo "::error::Time budget for step $NAME exhausted before attempt $attempt."
    break
  fi
  echo "::group::$NAME - agent attempt $attempt/$MAX_ATTEMPTS"
  PROMPT="$BASE_PROMPT"
  if [[ -n "$FEEDBACK" ]]; then
    PROMPT+=$'\n\n---\n## The verification of your previous attempt FAILED. Fix exactly this, then run bash scripts/phase3/verify.sh yourself until it passes.\n\n'"$FEEDBACK"
  fi
  claude -p "$PROMPT" \
    --model "$MODEL" \
    --allowedTools "$ALLOWED" \
    --permission-mode acceptEdits \
    --max-turns "$MAX_TURNS" \
    --max-budget-usd "$BUDGET" \
    --output-format text >"$LOG_DIR/$NAME.agent$attempt.log" 2>&1 || echo "agent exited non-zero (continuing to verification)"
  tail -n 40 "$LOG_DIR/$NAME.agent$attempt.log" || true
  echo "::endgroup::"

  echo "::group::$NAME - verification $attempt"
  if bash scripts/phase3/verify.sh >"$LOG_DIR/$NAME.verify$attempt.log" 2>&1; then
    tail -n 5 "$LOG_DIR/$NAME.verify$attempt.log"
    echo "::endgroup::"
    git add -A -- . ':!build'
    if git diff --cached --quiet; then
      echo "Step $NAME produced no changes (already done)."
    else
      git commit -q -m "refactor(phase3): $NAME" -m "Automated by scripts/phase3/run_step.sh; verified with scripts/phase3/verify.sh."
    fi
    git push origin HEAD
    exit 0
  fi
  echo "::endgroup::"
  FEEDBACK="$(tail -n 150 "$LOG_DIR/$NAME.verify$attempt.log")"
done

echo "::error::Step $NAME did not reach a green build."
exit 1
