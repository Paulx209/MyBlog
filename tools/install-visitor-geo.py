"""Install the pinned ip2region snapshot for local lookups, without sending IPs anywhere."""
import argparse
import hashlib
from pathlib import Path
import tempfile
from urllib.request import urlopen

REVISION = "9264e496f10be162eb9d7e68fb83471c01e73dc7"
SOURCE = f"https://raw.githubusercontent.com/lionsoul2014/ip2region/{REVISION}/data"
CHECKSUMS = {
    "ip2region_v4.xdb": "6521281ff8f6a9c03559cf8b140fc7d7e884e1d56fb439cc3e32dc533c8aea4e",
    "ip2region_v6.xdb": "ff19d609aed160428dc1070af2a9bcd1ddefbb2e74704086f6da701e4ef586f4",
}


def install(directory: Path) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=directory) as staging:
        for name, checksum in CHECKSUMS.items():
            digest = hashlib.sha256()
            with urlopen(f"{SOURCE}/{name}", timeout=60) as response, (Path(staging) / name).open("wb") as target:
                while block := response.read(1024 * 256):
                    digest.update(block)
                    target.write(block)
            if digest.hexdigest() != checksum:
                raise ValueError(f"Checksum mismatch for {name}")
        for name in CHECKSUMS:
            (Path(staging) / name).replace(directory / name)
    print(f"BLOG_ANALYTICS_GEO_DIR={directory.resolve()}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("directory", type=Path, nargs="?", default=Path(__file__).resolve().parents[1] / "data" / "geo")
    install(parser.parse_args().directory)
