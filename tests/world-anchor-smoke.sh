#!/usr/bin/env bash
set -euo pipefail
repo="$(cd "$(dirname "$0")/.." && pwd)"
python3 - "$repo" <<'PY'
from pathlib import Path
import sys
src=Path(sys.argv[1])/"src/main/java/uk/bendiebuildstudios/partygames"
world=(src/"PartyGamesWorldRenderer.java").read_text()
parade=(src/"PartyParadeExtraFloats.java").read_text()
assert "LevelRenderEvents.COLLECT_SUBMITS.register(PartyGamesWorldRenderer::render)" in world, "world feature submissions must be before prepareFrame"
assert "LevelRenderEvents.AFTER_SOLID_FEATURES.register(PartyGamesWorldRenderer::render)" not in world, "late submission uses a stale transform"
assert "context.levelState().cameraRenderState" in world and "Vec3 camera = cameraState.pos;" in world, "use render-frame camera snapshot"
assert "poseStack.translate(-camera.x, -camera.y, -camera.z)" in world, "subtract camera position exactly once"
assert "Vec3 camera=context.levelState().cameraRenderState.pos;" in world, "billboards use frame camera too"
assert parade.count("ctx.levelState().cameraRenderState.pos") >= 2, "parade camera-relative interactions use frame camera"
assert ".mainCamera().position()" not in world+parade, "never mix mutable camera state into frame submits"
assert "PoseStack poseStack = new PoseStack();" in world and "context.poseStack()" not in world, "private world pose stack"
assert "viewRotationMatrix" not in world, "vanilla applies view rotation/projection already"
print("World anchor contract checks passed (event ordering and camera snapshot; runtime visual check still required).")
PY
