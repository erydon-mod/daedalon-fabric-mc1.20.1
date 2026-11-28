"""Guard the horse outline cost without filling the gaps between supports."""
import math
import unittest

from decor_collision_data import grids


def support_count(grid, height):
    nx, ny, nz = grid.sizes
    y = int((height - grid.low[1]) * ny / (grid.high[1] - grid.low[1]))
    occupancy = int.from_bytes(grid.data, "little")
    cells = {(x, z) for x in range(nx) for z in range(nz)
             if occupancy >> ((x * ny + y) * nz + z) & 1}
    count = 0
    while cells:
        count += 1
        connected = [cells.pop()]
        while connected:
            x, z = connected.pop()
            for adjacent in ((x - 1, z), (x + 1, z), (x, z - 1), (x, z + 1)):
                if adjacent in cells:
                    cells.remove(adjacent)
                    connected.append(adjacent)
    return count


class HorseCollisionDetailTest(unittest.TestCase):
    def test_horse_lattices_keep_their_separate_ground_contacts(self):
        for name, expected in (("horse_standing_statue", {0.01: 4, 0.75: 4, 1.05: 4}),
                               ("horse_rearing_statue", {0.01: 3, 0.18: 3})):
            for angle in (0, 1):
                with self.subTest(mesh=name, angle=angle):
                    grid = grids()[name, angle]
                    self.assertEqual((0.0, 3.0), (grid.low[1], grid.high[1]))
                    self.assertEqual(
                        tuple(math.ceil((high - low) * 12 - 1e-7) for low, high in zip(grid.low, grid.high)),
                        grid.sizes,
                    )
                    for height, supports in expected.items():
                        self.assertEqual(supports, support_count(grid, height), height)
