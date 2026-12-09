"""Write the live theme as a Blender theme preset (.xml), loadable from Preferences > Themes."""
import bpy


def _val(obj, prop):
    v = getattr(obj, prop.identifier)
    if prop.type == "BOOLEAN" and not getattr(prop, "is_array", False):
        return "TRUE" if v else "FALSE"
    if prop.type == "ENUM":
        return " ".join(v) if prop.is_enum_flag else v
    if prop.type == "FLOAT" and prop.subtype in ("COLOR", "COLOR_GAMMA"):
        return "#" + "".join(f"{max(0, min(255, round(c * 255))):02x}" for c in v)
    if prop.type in ("FLOAT", "INT") and getattr(prop, "array_length", 0) > 0:
        return " ".join(f"{x:g}" for x in v)
    if prop.type == "FLOAT":
        return f"{v:g}"
    return str(v)


def _write(obj, indent, out):
    pad = "  " * indent
    attrs, children = [], []
    for prop in obj.bl_rna.properties:
        if prop.identifier in ("rna_type", "name", "filepath"):
            continue
        if prop.type == "POINTER":
            v = getattr(obj, prop.identifier)
            if v is not None:
                children.append((prop.identifier, v))
        elif prop.type == "COLLECTION":
            continue
        elif not prop.is_readonly:
            try:
                attrs.append(f'{prop.identifier}="{_val(obj, prop)}"')
            except Exception:
                pass
    tag = obj.bl_rna.identifier
    out.append(f"{pad}<{tag}" + "".join(f"\n{pad}  {a}" for a in attrs) + (">" if children else ">"))
    for ident, child in children:
        out.append(f"{pad}  <{ident}>")
        _write(child, indent + 2, out)
        out.append(f"{pad}  </{ident}>")
    out.append(f"{pad}</{tag}>")


def write(filepath, theme=None):
    theme = theme or bpy.context.preferences.themes[0]
    out = ["<bpy>"]
    _write(theme, 1, out)
    style = bpy.context.preferences.ui_styles[0]
    _write(style, 1, out)
    out.append("</bpy>")
    with open(filepath, "w", encoding="utf-8") as fh:
        fh.write("\n".join(out) + "\n")
