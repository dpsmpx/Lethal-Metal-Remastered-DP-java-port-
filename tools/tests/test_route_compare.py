import importlib.util
import unittest
from pathlib import Path

spec=importlib.util.spec_from_file_location("route_compare",Path(__file__).resolve().parents[1]/"route_compare.py")
route=importlib.util.module_from_spec(spec)
spec.loader.exec_module(route)

def sample(tick, x=200, mask=32):
    return dict(tick=str(tick),key_mask=str(mask),screen="0",x=str(x),y="332",hp="2",ammo="5")

def observation(plan, frame, **changes):
    row={"expected_tick":plan["tick"],"actual_frame_offset":str(frame),"mask":plan["key_mask"],
         "key":str(route.MASKS[int(plan["key_mask"])])}
    for key in route.FIELDS:
        row["expected_"+key]=plan[key]
        row["actual_"+key]=str(changes.get(key,plan[key]))
    row["match"]=str(all(row["expected_"+k]==row["actual_"+k] for k in route.FIELDS)).lower()
    return row

class RouteCompareTest(unittest.TestCase):
    def test_exact(self):
        plan=[sample(1),sample(2,210)]
        report=route.analyze(plan,[observation(p,i) for i,p in enumerate(plan,1)])
        self.assertIsNone(report["first_divergence"])
        self.assertEqual(report["matching_samples"],2)
        self.assertTrue(report["keypad"]["alive_crossing_observed"])

    def test_partial_divergence(self):
        plan=[sample(1),sample(2,210),sample(3,220,256),sample(4,225,256)]
        actual=[observation(plan[0],1),observation(plan[1],3,x=205,hp=1),
                observation(plan[2],3,x=205,hp=1)]
        report=route.analyze(plan,actual)
        self.assertFalse(report["complete_observation"])
        self.assertEqual(report["first_divergence"]["tick"],2)
        self.assertEqual(report["mismatch_counts"]["x"],2)
        self.assertEqual(report["frame_offset_gaps"],[{"tick":2,"extra_frames":1}])
        self.assertEqual(report["repeated_frame_samples"],[3])
        self.assertEqual(report["max_manhattan_position_error"],15)
        self.assertFalse(report["keypad"]["alive_crossing_observed"])
        self.assertEqual(len(report["segments"]),2)

    def test_invalid_expected(self):
        plan=[sample(1)]
        actual=[observation(plan[0],1)]
        actual[0]["expected_x"]="999"
        with self.assertRaises(ValueError): route.analyze(plan,actual)

    def test_bad_match_or_mask(self):
        plan=[sample(1)]
        for field,value in (("match","false"),("key","53"),("expected_tick","2")):
            actual=[observation(plan[0],1)]
            actual[0][field]=value
            with self.assertRaises(ValueError): route.analyze(plan,actual)

    def test_empty_and_reversed_frames(self):
        with self.assertRaises(ValueError): route.analyze([],[])
        plan=[sample(1),sample(2)]
        with self.assertRaises(ValueError):
            route.analyze(plan,[observation(plan[0],2),observation(plan[1],1)])

if __name__=="__main__":
    unittest.main()
