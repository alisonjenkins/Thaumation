#!/usr/bin/env bash
# Run a command in its own invisible sway session that still uses a real GPU.
# usage: dev/headless.sh COMMAND [ARG...]   (inside `nix develop .#vis-storm`)
#
# VISSTORM_GPU   render node, e.g. /dev/dri/renderD129 (default: sway's choice)
# VISSTORM_SIZE  screen size (default 1920x1080)
set -euo pipefail

: "${VISSTORM_WORK:?run this inside nix develop .#vis-storm}"
[ $# -gt 0 ] || { echo "usage: $0 COMMAND [ARG...]" >&2; exit 2; }

# A private runtime dir keeps the real desktop's Wayland and audio sockets out of reach.
run=$(mktemp -d "$VISSTORM_WORK/tmp/headless.XXXXXX")
chmod 700 "$run"
trap 'rm -rf "$run"' EXIT

printf '#!/usr/bin/env bash\n%s >> /proc/%s/fd/1 2>&1\necho $? > %q\nswaymsg exit\n' "${*@Q}" "$$" "$run/status" > "$run/job"
chmod +x "$run/job"
cat > "$run/config" <<CONF
xwayland force
output HEADLESS-1 resolution ${VISSTORM_SIZE:-1920x1080} position 0 0
default_border none
focus_on_window_activation focus
exec $run/job
CONF

unset WAYLAND_DISPLAY DISPLAY SWAYSOCK I3SOCK PULSE_SERVER PIPEWIRE_REMOTE
[ -z "${VISSTORM_GPU:-}" ] || export WLR_RENDER_DRM_DEVICE="$VISSTORM_GPU"
export XDG_RUNTIME_DIR="$run" WLR_BACKENDS=headless WLR_LIBINPUT_NO_DEVICES=1 \
  ALSOFT_DRIVERS=null XDG_CURRENT_DESKTOP=sway

sway -c "$run/config" > "$VISSTORM_WORK/sway.log" 2>&1 || true
[ -f "$run/status" ] || { echo "the job never finished; see $VISSTORM_WORK/sway.log" >&2; exit 1; }
exit "$(cat "$run/status")"
