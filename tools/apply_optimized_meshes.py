"""Install the reviewed render meshes into the staged Daedalon resources."""
from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import re


ROOT = Path(__file__).resolve().parents[1]
ASSET_DIRECTORY = Path('assets/daedalon/models/mesh')
SOURCE_DIRECTORY = ROOT / 'src/main/resources' / ASSET_DIRECTORY
OPTIMIZED_DIRECTORY = ROOT / 'src/main/optimized-meshes'


def optimized_meshes() -> dict[str, bytes]:
    manifest = json.loads((OPTIMIZED_DIRECTORY / 'manifest.json').read_text(encoding='utf-8'))
    candidates = {path.name for path in OPTIMIZED_DIRECTORY.glob('*.obj')}
    if candidates != manifest.keys():
        raise ValueError('Optimized mesh files differ from their manifest')

    result = {}
    for name, expected in sorted(manifest.items()):
        if re.fullmatch(r'[a-z0-9_]+\.obj', name) is None:
            raise ValueError(f'Invalid optimized mesh name {name}')
        source = (SOURCE_DIRECTORY / name).read_bytes()
        optimized = (OPTIMIZED_DIRECTORY / name).read_bytes()
        if hashlib.sha256(source).hexdigest() != expected['source_sha256']:
            raise ValueError(f'{name} changed after its optimized mesh was reviewed')
        if hashlib.sha256(optimized).hexdigest() != expected['optimized_sha256']:
            raise ValueError(f'{name} does not match the reviewed optimized mesh')
        result[name] = optimized
    return result


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('stage_root', type=Path)
    args = parser.parse_args()
    destination = args.stage_root / ASSET_DIRECTORY
    for name, data in optimized_meshes().items():
        staged = destination / name
        if not staged.is_file():
            raise FileNotFoundError(f'Staged mesh is missing {staged}')
        staged.write_bytes(data)


if __name__ == '__main__':
    main()
