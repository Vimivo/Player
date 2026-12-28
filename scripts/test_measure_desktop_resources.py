import unittest

from measure_desktop_resources import check_progress, progress


class ProgressTest(unittest.TestCase):
    def test_audio_and_presentation_advance(self):
        check_progress((1000, -1), (2000, -1))
        check_progress((1000, 30), (2000, 60))

    def test_missing_paused_and_finished_runs_are_invalid(self):
        for state in ("Paused", "Completed", "Idle", "Error"):
            with self.assertRaises(RuntimeError):
                progress(f"VIMIVO_PROGRESS Playing 500 20\nVIMIVO_PROGRESS {state} 600 22")
        with self.assertRaises(RuntimeError):
            progress("VIMIVO_STARTUP window=400")

    def test_stalled_renderer_or_clock_is_invalid(self):
        for after in ((2000, 30), (1000, 60), (900, 60), (2000, -1)):
            with self.assertRaises(RuntimeError):
                check_progress((1000, 30), after)


if __name__ == "__main__":
    unittest.main()
