"""Regenerate the packed resource and cast independent triangle rays across every compiled pose."""
import subprocess
import sys
import unittest

from decor_collision_data import ROOT


class DecorCollisionTest(unittest.TestCase):
    def test_all_compiled_meshes_match_the_placed_source_and_triangle_rays(self):
        subprocess.run([sys.executable, str(ROOT / "tools/generate_decor_collision.py"), "--audit"], check=True)
