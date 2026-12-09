"""Reference data shared with the Telchar Android app (ForgeModel.kt).

Units: 1 Blender unit = 1 mm once the scene is set up by Telchar.
"""
from math import pi

# name, density g/cm3, base colour (linear-ish sRGB hex), edge tint hex
METALS = [
    ("Sterling silver", 10.36, "#C9D6E3", "#E9EEF2"),
    ("Fine silver", 10.49, "#E3EAF0", "#F4F7FA"),
    ("9k yellow", 11.2, "#D9B56A", "#EFD9A0"),
    ("14k yellow", 13.1, "#E2BE62", "#F3DC98"),
    ("18k yellow", 15.5, "#E8C46A", "#F7E2A2"),
    ("18k rose", 15.1, "#E9A58A", "#F6CDB8"),
    ("18k white", 15.9, "#DCE3E8", "#EEF2F5"),
    ("22k yellow", 17.8, "#F0C850", "#FBE38E"),
    ("Platinum 950", 21.0, "#C8D0D8", "#DEE3E8"),
    ("Palladium 950", 12.0, "#C2C9CF", "#DADFE3"),
    ("Copper", 8.96, "#D9824F", "#F2B48C"),
    ("Brass", 8.5, "#D6B85A", "#EED68E"),
    ("Titanium", 4.51, "#9AA4AE", "#BCC4CB"),
]

# name, specific gravity, mohs, colour, refractive index, dispersion (B-G), Abbe number
GEMS = [
    ("Diamond", 3.52, 10.0, "#F4FAFF", 2.417, 0.044, 55.0),
    ("Moissanite", 3.21, 9.25, "#F2FFF9", 2.65, 0.104, 22.0),
    ("Sapphire", 4.00, 9.0, "#2E55E0", 1.770, 0.018, 72.0),
    ("Ruby", 4.00, 9.0, "#D81E4A", 1.770, 0.018, 72.0),
    ("Emerald", 2.72, 7.5, "#14A866", 1.577, 0.014, 56.0),
    ("Aquamarine", 2.69, 7.5, "#7FD8F0", 1.577, 0.014, 56.0),
    ("Garnet", 4.05, 7.0, "#8E1428", 1.760, 0.022, 50.0),
    ("Amethyst", 2.65, 7.0, "#8A4FD8", 1.544, 0.013, 69.0),
    ("Topaz", 3.53, 8.0, "#7EC8F2", 1.619, 0.014, 49.0),
    ("Peridot", 3.34, 6.5, "#9CD040", 1.654, 0.020, 47.0),
    ("Tourmaline", 3.06, 7.0, "#E86FA0", 1.624, 0.017, 47.0),
    ("Tanzanite", 3.35, 6.0, "#5A4AC8", 1.691, 0.021, 40.0),
    ("Opal", 2.15, 5.5, "#BFE8E0", 1.450, 0.0, 0.0),
    ("Moonstone", 2.57, 6.0, "#D8E6F0", 1.520, 0.012, 60.0),
    ("Cubic zirconia", 5.80, 8.0, "#F6F6F6", 2.150, 0.060, 33.0),
    ("Quartz (clear)", 2.65, 7.0, "#F8FAFC", 1.544, 0.013, 69.0),
    ("Spinel", 3.60, 8.0, "#E0447A", 1.718, 0.020, 41.0),
]

UK = ["A", "A½", "B", "B½", "C", "C½", "D", "D½", "E", "E½", "F", "F½", "G", "G½", "H", "H½", "I", "I½",
      "J", "J½", "K", "K½", "L", "L½", "M", "M½", "N", "N½", "O", "O½", "P", "P½", "Q", "Q½", "R", "R½",
      "S", "S½", "T", "T½", "U", "U½", "V", "V½", "W", "W½", "X", "X½", "Y", "Y½", "Z", "Z½"]


def hex_rgb(h):
    h = h.lstrip("#")
    srgb = [int(h[i:i + 2], 16) / 255 for i in (0, 2, 4)]
    return tuple(c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4 for c in srgb)


def us_to_diameter(us):
    """Inner diameter in mm for a US/Canada size (same formula as the app)."""
    return 11.63 + 0.8128 * us


def diameter_to_us(d):
    return (d - 11.63) / 0.8128


def size_labels(us):
    d = us_to_diameter(us)
    circ = d * pi
    # UK: A is 37.8 mm circumference, each half size ~0.625 mm (1.25 mm per letter)
    uk_i = round((circ - 37.8) / 0.625)
    uk = UK[uk_i] if 0 <= uk_i < len(UK) else "?"
    return {"us": us, "diameter": d, "circumference": circ, "uk": uk, "eu": round(circ)}


def metal_items():
    return [(str(i), m[0], f"{m[1]} g/cm³") for i, m in enumerate(METALS)]


def gem_items():
    return [(str(i), g[0], f"SG {g[1]} · RI {g[4]} · Mohs {g[2]}") for i, g in enumerate(GEMS)]


def carats(volume_mm3, sg):
    return volume_mm3 * sg / 200.0


def grams(volume_mm3, density):
    return volume_mm3 / 1000.0 * density
