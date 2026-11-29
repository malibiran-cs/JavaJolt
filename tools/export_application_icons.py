"""Export team icon assets. Development only: Python + Pillow, never a runtime dependency."""
import hashlib
from pathlib import Path
import struct
import sys

sys.dont_write_bytecode = True
from PIL import Image
from export_character_sprites import read_aseprite

ROOT = Path(__file__).resolve().parents[1]
ART = ROOT / "art-source" / "icons"
SOURCE = ART / "javajoltIcon.aseprite"
RUNTIME = ROOT / "src" / "edu" / "batstateu" / "javajolt" / "ui" / "swing" / "assets" / "icons"
MASTER_SIDE = 88
SIZES = (16, 24, 32, 48, 64, 128, 256)


def ico_bitmap(image):
    """32-bit bottom-up DIB plus an explicit 1-bit transparency mask."""
    size = image.width
    pixels = bytearray()
    mask = bytearray()
    mask_stride = ((size + 31) // 32) * 4
    for y in range(size - 1, -1, -1):
        mask_row = bytearray(mask_stride)
        for x in range(size):
            red, green, blue, alpha = image.getpixel((x, y))
            pixels.extend((blue, green, red, alpha))
            if alpha == 0:
                mask_row[x // 8] |= 1 << (7 - x % 8)
        mask.extend(mask_row)
    header = struct.pack("<IiiHHIIiiII", 40, size, size * 2, 1, 32, 0, len(pixels), 0, 0, 0, 0)
    return header + bytes(pixels) + bytes(mask)


def export():
    original = SOURCE.read_bytes()
    source_hash = hashlib.sha256(original).hexdigest()
    source = read_aseprite(SOURCE)
    bounds = source.getchannel("A").getbbox()
    if bounds is None:
        raise ValueError("The application icon has no visible artwork")
    artwork = source.crop(bounds)
    if max(artwork.size) > MASTER_SIDE - 8:
        raise ValueError("Artwork needs a larger MASTER_SIDE to retain transparent padding")
    master = Image.new("RGBA", (MASTER_SIDE, MASTER_SIDE), (0, 0, 0, 0))
    origin = ((MASTER_SIDE - artwork.width) // 2, (MASTER_SIDE - artwork.height) // 2)
    master.paste(artwork, origin)
    assert master.crop((origin[0], origin[1], origin[0] + artwork.width, origin[1] + artwork.height)).tobytes() == artwork.tobytes()
    ART.mkdir(parents=True, exist_ok=True)
    RUNTIME.mkdir(parents=True, exist_ok=True)
    master.save(ART / "javajolt_icon_master.png", optimize=True)
    palette = set(master.get_flattened_data())
    entries = []
    offset = 6 + 16 * len(SIZES)
    directory = bytearray(struct.pack("<HHH", 0, 1, len(SIZES)))
    for size in SIZES:
        icon = master.resize((size, size), Image.Resampling.NEAREST)
        file = RUNTIME / f"javajolt_{size}.png"
        icon.save(file, optimize=True)
        assert icon.getchannel("A").getextrema() == (0, 255)
        assert set(icon.get_flattened_data()).issubset(palette)
        box = icon.getchannel("A").getbbox()
        assert box[0] > 0 and box[1] > 0 and box[2] < size and box[3] < size
        # Use classic masked DIBs for small sizes and a lossless PNG for the large frame.
        payload = file.read_bytes() if size == 256 else ico_bitmap(icon)
        directory.extend(struct.pack("<BBBBHHII", size % 256, size % 256, 0, 0, 1, 32, len(payload), offset))
        entries.append(payload)
        offset += len(payload)
        print(f"PNG {size}x{size}: alpha bounds {box}, {file.stat().st_size} bytes")
    ico = ART / "javajolt.ico"
    ico.write_bytes(bytes(directory) + b"".join(entries))
    with Image.open(ico) as decoded:
        assert decoded.format == "ICO"
        assert decoded.ico.sizes() == {(size, size) for size in SIZES}
        for size in SIZES:
            with Image.open(RUNTIME / f"javajolt_{size}.png") as expected:
                assert decoded.ico.getimage((size, size)).convert("RGBA").tobytes() == expected.convert("RGBA").tobytes()
    assert SOURCE.read_bytes() == original
    print(f"Source {source.size}, visible bounds {bounds}; master {master.size}, origin {origin}")
    print(f"Source SHA-256 unchanged: {source_hash}")
    print(f"ICO verified: six masked RGBA DIBs plus a 256px PNG, {ico.stat().st_size} bytes")


if __name__ == "__main__":
    export()
