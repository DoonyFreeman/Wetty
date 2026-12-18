"""Wetty's editable lighting stage. Run inside a fresh background Blender process."""

from math import radians
from pathlib import Path
import sys

import bpy
from mathutils import Vector


def linear(hex_rgb):
    def channel(pair):
        x = int(pair, 16) / 255
        return x / 12.92 if x <= 0.04045 else ((x + 0.055) / 1.055) ** 2.4

    return tuple(channel(hex_rgb[i:i + 2]) for i in (0, 2, 4))


def material(name, color, roughness, transmission=0, coat=0, coat_roughness=0.1, ior=1.45):
    mat = bpy.data.materials.new(name)
    mat.use_fake_user = True
    if mat.node_tree is None:
        mat.use_nodes = True
    shader = next(n for n in mat.node_tree.nodes if n.type == 'BSDF_PRINCIPLED')
    for socket, value in {
        "Base Color": (*linear(color), 1),
        "Roughness": roughness,
        "Transmission Weight": transmission,
        "Coat Weight": coat,
        "Coat Roughness": coat_roughness,
        "IOR": ior,
    }.items():
        shader.inputs[socket].default_value = value
    mat.diffuse_color = (*linear(color), 1)
    return mat


def palette():
    material("W_Gel", "FF9DC0", 0.14, 0.62, 0.38, 0.075, 1.37)
    material("W_Paw", "FFABBB", 0.22, 0.24, 0.32, 0.105, 1.39)
    material("W_Eye", "370D2D", 0.19, coat=0.38)
    material("W_Line", "59132F", 0.43)
    material("W_Mouth", "791737", 0.48)
    material("W_Tongue", "FF788B", 0.32)
    material("W_Frame", "55173A", 0.25, coat=0.2)
    material("W_Book", "E75C8E", 0.36, coat=0.12)
    material("W_Paper", "FFEDD9", 0.68)


def area(stage, name, xyz, wh, power, color, roll=0):
    light = bpy.data.lights.new(name, 'AREA')
    light.shape = 'RECTANGLE'
    light.size, light.size_y = wh
    light.energy = power
    light.color = linear(color)
    obj = bpy.data.objects.new(name, light)
    stage.objects.link(obj)
    obj.location = xyz
    rotation = (Vector((0, 0, 1)) - obj.location).to_track_quat('-Z', 'Y')
    obj.rotation_euler = rotation.to_euler()
    obj.rotation_euler.rotate_axis('Z', radians(roll))


def build_studio():
    scene = bpy.context.scene
    # Keep factory resources in the file, but exclude the default cube and lights.
    for obj in list(scene.objects):
        bpy.data.objects.remove(obj, do_unlink=True)
    stage = bpy.data.collections.new("W_Studio")
    scene.collection.children.link(stage)
    cam = bpy.data.cameras.new("W_Front")
    cam.type = 'ORTHO'
    cam.ortho_scale = 2.55
    scene.camera = bpy.data.objects.new(cam.name, cam)
    stage.objects.link(scene.camera)
    scene.camera.location = (0, -8, 1.08)
    scene.camera.rotation_euler = (radians(90), 0, 0)
    area(stage, "Key", (-2.4, -2.7, 3.8), (0.72, 2.8), 135, "FFF4F4", -32)
    area(stage, "Rim", (2.1, 0.7, 2.7), (0.42, 2.5), 110, "FFE2FA", 18)
    area(stage, "Fill", (1.7, -3, 1.7), (2.5, 2.5), 46, "FFEEF4")
    area(stage, "Low", (-1.6, 0.4, 0.16), (1.5, 0.24), 34, "FFDACE")
    world = bpy.data.worlds.new("W_Softbox")
    scene.world = world
    if world.node_tree is None:
        world.use_nodes = True
    bg = next(n for n in world.node_tree.nodes if n.type == 'BACKGROUND')
    bg.inputs["Color"].default_value = (*linear("FFEFF5"), 1)
    bg.inputs["Strength"].default_value = 0.42
    scene.render.engine = 'CYCLES'
    scene.cycles.samples = 32
    scene.cycles.use_denoising = True
    scene.cycles.max_bounces = 10
    scene.cycles.transmission_bounces = 8
    scene.cycles.film_transparent_glass = True
    scene.cycles.film_transparent_roughness = 0.20
    scene.render.film_transparent = True
    scene.render.image_settings.file_format = 'PNG'
    scene.render.image_settings.color_mode = 'RGBA'
    scene.render.image_settings.color_depth = '16'
    scene.view_settings.view_transform = 'AgX'
    scene.render.resolution_x = scene.render.resolution_y = 512
    scene.render.resolution_percentage = 100
    scene.render.fps = 24
    scene.render.fps_base = 1
    scene.frame_start, scene.frame_end = 1, 48
    scene.render.filepath = "//frames/wetty_"
    palette()
    return scene


if __name__ == "__main__":
    if not bpy.app.background or bpy.data.filepath:
        raise RuntimeError("Start a fresh background instance with --factory-startup and no input file")
    args = sys.argv[sys.argv.index("--") + 1:] if "--" in sys.argv else []
    if len(args) != 1 or Path(args[0]).suffix.lower() != ".blend":
        raise SystemExit("Pass -- path/to/new.blend")
    output = Path(args[0]).resolve()
    if output.exists():
        raise FileExistsError(output)
    output.parent.mkdir(parents=True, exist_ok=True)
    build_studio()
    bpy.ops.wm.save_as_mainfile(filepath=str(output))
