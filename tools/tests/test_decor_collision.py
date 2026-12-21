"""Regenerate the packed resource and cast independent triangle rays across every compiled pose."""
import math
import subprocess
import sys
import unittest

from decor_collision_data import ROOT, grids
from tools.apply_optimized_meshes import sculpture_meshes


class DecorCollisionTest(unittest.TestCase):
    def test_all_compiled_meshes_match_the_placed_source_and_triangle_rays(self):
        subprocess.run([sys.executable, str(ROOT / "tools/generate_decor_collision.py"), "--audit"], check=True)

    def test_both_sculpture_grids_cover_the_shipped_vertices_and_stop_at_their_bounds(self):
        sculptures = sculpture_meshes()
        expected = {key for key, angle in grids() if angle == 0
                    and (key.startswith(("bust_", "statue_")) or key.endswith("_statue"))}
        self.assertEqual(expected - {"horse_standing_statue", "horse_rearing_statue"}, set(sculptures))
        for key, (path, definition) in sculptures.items():
            points = [tuple(map(float, line.split()[1:4])) for line in path.read_bytes().splitlines()
                      if line.startswith(b"v ")]
            if definition.get("fit_to_block", True):
                low = tuple(map(min, zip(*points)))
                high = tuple(map(max, zip(*points)))
                span = max(b - a for a, b in zip(low, high))
                origin = ((low[0] + high[0]) / 2, low[1], (low[2] + high[2]) / 2)
                points = [tuple((v - o) / span for v, o in zip(p, origin)) for p in points]
                centre = 0
            else:
                centre = .5
            sx, sy, sz = definition["scale"]
            tx, ty, tz = definition["translate"]
            placed = [(x * sx + tx - centre, y * sy + ty, z * sz + tz - centre) for x, y, z in points]
            diagonal = [((x - z) * math.sqrt(.5), y, (x + z) * math.sqrt(.5)) for x, y, z in placed]
            for angle, vertices in enumerate((placed, diagonal)):
                with self.subTest(mesh=key, angle=angle):
                    grid = grids()[key, angle]
                    self.assertAlmostEqual(0, grid.low[1], delta=1e-6)
                    for axis, coordinates in enumerate(zip(*vertices)):
                        self.assertAlmostEqual(min(coordinates), grid.low[axis], delta=1e-6)
                        self.assertAlmostEqual(max(coordinates), grid.high[axis], delta=1e-6)
                    for vertex in vertices:
                        self.assertTrue(grid.contains(vertex), vertex)
