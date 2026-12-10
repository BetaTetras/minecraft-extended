"""Convertit un schéma Sponge (.schem, v2 ou v3) en fichier de structure vanilla (.nbt).

Usage : python schem_to_nbt.py entree.schem sortie.nbt [--dump]

Aucun module à installer : lecture et écriture NBT faites à la main.
--dump affiche les couches (une lettre par bloc) pour repérer les éléments de la structure.
"""
import gzip
import io
import struct
import sys

END, BYTE, SHORT, INT, LONG, FLOAT, DOUBLE, BYTE_ARRAY, STRING, LIST, COMPOUND, INT_ARRAY, LONG_ARRAY = range(13)


class Tag:
    """Une valeur NBT avec son type (pour réécrire exactement le bon type)."""

    def __init__(self, kind, value, item_kind=None):
        self.kind = kind
        self.value = value
        self.item_kind = item_kind

    def __repr__(self):
        return f"Tag({self.kind}, {self.value!r})"


def read_string(f):
    (n,) = struct.unpack(">H", f.read(2))
    return f.read(n).decode("utf-8")


def read_payload(f, kind):
    if kind == BYTE:
        return Tag(kind, struct.unpack(">b", f.read(1))[0])
    if kind == SHORT:
        return Tag(kind, struct.unpack(">h", f.read(2))[0])
    if kind == INT:
        return Tag(kind, struct.unpack(">i", f.read(4))[0])
    if kind == LONG:
        return Tag(kind, struct.unpack(">q", f.read(8))[0])
    if kind == FLOAT:
        return Tag(kind, struct.unpack(">f", f.read(4))[0])
    if kind == DOUBLE:
        return Tag(kind, struct.unpack(">d", f.read(8))[0])
    if kind == BYTE_ARRAY:
        (n,) = struct.unpack(">i", f.read(4))
        return Tag(kind, f.read(n))
    if kind == STRING:
        return Tag(kind, read_string(f))
    if kind == LIST:
        item = f.read(1)[0]
        (n,) = struct.unpack(">i", f.read(4))
        return Tag(kind, [read_payload(f, item) for _ in range(n)], item)
    if kind == COMPOUND:
        out = {}
        while True:
            t = f.read(1)[0]
            if t == END:
                return Tag(kind, out)
            name = read_string(f)
            out[name] = read_payload(f, t)
    if kind == INT_ARRAY:
        (n,) = struct.unpack(">i", f.read(4))
        return Tag(kind, list(struct.unpack(f">{n}i", f.read(4 * n))))
    if kind == LONG_ARRAY:
        (n,) = struct.unpack(">i", f.read(4))
        return Tag(kind, list(struct.unpack(f">{n}q", f.read(8 * n))))
    raise ValueError(f"type NBT inconnu {kind}")


def write_string(f, s):
    b = s.encode("utf-8")
    f.write(struct.pack(">H", len(b)))
    f.write(b)


def write_payload(f, tag):
    k, v = tag.kind, tag.value
    if k == BYTE:
        f.write(struct.pack(">b", v))
    elif k == SHORT:
        f.write(struct.pack(">h", v))
    elif k == INT:
        f.write(struct.pack(">i", v))
    elif k == LONG:
        f.write(struct.pack(">q", v))
    elif k == FLOAT:
        f.write(struct.pack(">f", v))
    elif k == DOUBLE:
        f.write(struct.pack(">d", v))
    elif k == BYTE_ARRAY:
        f.write(struct.pack(">i", len(v)))
        f.write(v)
    elif k == STRING:
        write_string(f, v)
    elif k == LIST:
        item = tag.item_kind if v else (tag.item_kind or END)
        f.write(bytes([item]))
        f.write(struct.pack(">i", len(v)))
        for x in v:
            write_payload(f, x)
    elif k == COMPOUND:
        for name, x in v.items():
            f.write(bytes([x.kind]))
            write_string(f, name)
            write_payload(f, x)
        f.write(bytes([END]))
    elif k == INT_ARRAY:
        f.write(struct.pack(">i", len(v)))
        f.write(struct.pack(f">{len(v)}i", *v))
    elif k == LONG_ARRAY:
        f.write(struct.pack(">i", len(v)))
        f.write(struct.pack(f">{len(v)}q", *v))


def read_varints(data):
    out, i = [], 0
    while i < len(data):
        value, shift = 0, 0
        while True:
            b = data[i]
            i += 1
            value |= (b & 0x7F) << shift
            if not b & 0x80:
                break
            shift += 7
        out.append(value)
    return out


def parse_state(text):
    """'minecraft:lantern[hanging=false]' -> ('minecraft:lantern', {'hanging': 'false'})"""
    if "[" not in text:
        return text, {}
    name, rest = text.split("[", 1)
    props = {}
    for pair in rest.rstrip("]").split(","):
        if pair:
            key, value = pair.split("=", 1)
            props[key] = value
    return name, props


def convert(src, dst, dump=False):
    with gzip.open(src, "rb") as f:
        raw = f.read()
    f = io.BytesIO(raw)
    f.read(1)
    read_string(f)
    root = read_payload(f, COMPOUND).value
    schem = root["Schematic"].value if "Schematic" in root else root
    version = schem.get("Version", Tag(INT, 2)).value
    width, height, length = (schem[k].value for k in ("Width", "Height", "Length"))
    if version >= 3:
        blocks = schem["Blocks"].value
        palette, data = blocks["Palette"].value, blocks["Data"].value
        block_entities = blocks.get("BlockEntities", Tag(LIST, [])).value
    else:
        palette, data = schem["Palette"].value, schem["BlockData"].value
        block_entities = schem.get("BlockEntities", Tag(LIST, [])).value
    data_version = schem.get("DataVersion", Tag(INT, 4671)).value
    by_index = {tag.value: name for name, tag in palette.items()}
    indices = read_varints(data)
    assert len(indices) == width * height * length, "taille des données inattendue"

    # Palette du fichier .nbt : l'ordre de la palette Sponge, sans les blocs inutilisés.
    states, state_index = [], {}
    blocks_out = []
    letters, legend = {}, {}
    for y in range(height):
        layer = []
        for z in range(length):
            row = ""
            for x in range(width):
                name = by_index[indices[(y * length + z) * width + x]]
                if name not in state_index:
                    state_index[name] = len(states)
                    states.append(name)
                blocks_out.append((x, y, z, state_index[name]))
                if name not in letters:
                    letters[name] = "." if name == "minecraft:air" else chr(ord("A") + len([n for n in letters if n != "minecraft:air"]))
                    legend[letters[name]] = name
                row += letters[name]
            layer.append(row)
        if dump:
            print(f"--- couche y={y} (x vers la droite, z vers le bas)")
            print("\n".join(layer))
    if dump:
        for letter, name in legend.items():
            print(letter, name)

    nbt_entities = {}
    for be in block_entities:
        v = be.value
        x, y, z = v["Pos"].value
        nbt = dict(v.get("Data", Tag(COMPOUND, {})).value)
        nbt.pop("id", None)
        nbt_entities[(x, y, z)] = Tag(COMPOUND, nbt)

    palette_tags = []
    for text in states:
        name, props = parse_state(text)
        entry = {"Name": Tag(STRING, name)}
        if props:
            entry["Properties"] = Tag(COMPOUND, {k: Tag(STRING, val) for k, val in props.items()})
        palette_tags.append(Tag(COMPOUND, entry))
    block_tags = []
    for x, y, z, state in blocks_out:
        entry = {"pos": Tag(LIST, [Tag(INT, x), Tag(INT, y), Tag(INT, z)], INT), "state": Tag(INT, state)}
        if (x, y, z) in nbt_entities:
            entry["nbt"] = nbt_entities[(x, y, z)]
        block_tags.append(Tag(COMPOUND, entry))
    out = Tag(COMPOUND, {
        "DataVersion": Tag(INT, data_version),
        "size": Tag(LIST, [Tag(INT, width), Tag(INT, height), Tag(INT, length)], INT),
        "palette": Tag(LIST, palette_tags, COMPOUND),
        "blocks": Tag(LIST, block_tags, COMPOUND),
        "entities": Tag(LIST, [], COMPOUND),
    })
    buf = io.BytesIO()
    buf.write(bytes([COMPOUND]))
    write_string(buf, "")
    write_payload(buf, out)
    with gzip.open(dst, "wb") as f:
        f.write(buf.getvalue())
    print(f"{src} -> {dst} : {width}x{height}x{length}, {len(states)} états, DataVersion {data_version}")


if __name__ == "__main__":
    convert(sys.argv[1], sys.argv[2], "--dump" in sys.argv)
