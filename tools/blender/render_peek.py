"""Render the two layers for Wetty peeking over a panel from Wetty_v004.blend."""
from math import radians
from pathlib import Path
import sys

import bpy
from mathutils import Vector

output = Path(sys.argv[sys.argv.index("--") + 1]).resolve()
output.mkdir(parents=True, exist_ok=True)
scene = bpy.context.scene
scene.cycles.samples = 72
scene.render.resolution_x = 512
scene.render.resolution_y = 512
scene.render.resolution_percentage = 100
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.render.image_settings.color_depth = "8"
scene.render.film_transparent = True
scene.camera.location.z = 1.25
scene.camera.data.ortho_scale = 1.94

for name in ("W_Shadow", "REF"):
    bpy.data.collections[name].hide_render = True

paws = [scene.objects["Paw.L"], scene.objects["Paw.R"]]
for paw, x in zip(paws, (-0.56, 0.60)):
    paw.location = Vector((x, -0.66, 0.75))
    paw.scale *= 0.76
    paw.rotation_euler.y = radians(-13 if x < 0 else 13)
    paw.hide_render = True

scene.render.filepath = str(output / "body.png")
bpy.ops.render.render(write_still=True)

for name in ("W_Body", "W_Bubbles", "W_Face", "W_Limbs"):
    for obj in bpy.data.collections[name].objects:
        obj.visible_camera = obj in paws
for paw in paws:
    paw.hide_render = False

scene.render.filepath = str(output / "paws.png")
bpy.ops.render.render(write_still=True)
