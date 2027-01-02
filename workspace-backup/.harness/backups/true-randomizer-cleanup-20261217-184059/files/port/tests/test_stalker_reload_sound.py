"""Regression checks for the Stalker-only TMP reload sound change."""

from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]


class StalkerReloadSound(unittest.TestCase):
    def test_second_object_cue_is_stalker_only_suppressed(self):
        patch = (ROOT / 'port/whole/patches/0317-stalker-reload-sound.patch').read_text()
        self.assertIn('extern "C" void* re4_stalker_entry(unsigned no);', patch)
        self.assertIn('if (!re4_stalker_entry(0x15))', patch)
        self.assertIn('SndCall(2, 4, &pList->world, 0, 0, 0);', patch)
        self.assertIn('ItemMgr.reload();', patch)


if __name__ == '__main__':
    unittest.main()
