# Build B return records versus US GameCube door areas

One row per top-level `Tools/DoorRandomizerData/Return/*.txt`, excluding `_test`. Compare header endpoints to `.harness/analysis/gc_survey.json`. `gc_rooms.py doors r101` and `doors r102` were also run directly against the USA ISO. Lists are GameCube areas pointing to the named destination, not verified arrival transforms. Missing means not matched by this survey, not impossible. Counts: {'same areas both ways': 210, 'destinations only': 18, 'not matched both ways': 13, 'empty header': 1}.

| PC endpoints or unresolved file | GC outward areas | GC return areas | Result |
|---|---|---|---|
| r100:0 → r101:0 | [0] | [0] | same areas both ways |
| r101:0 → r100:0 | [0] | [0] | same areas both ways |
| r101:1 → r105:1 | [1] | [1] | same areas both ways |
| r101:25 → r102:0 | [25] | [0] | same areas both ways |
| r101:2 → r103:0 | [2] | [0] | same areas both ways |
| r102:0 → r101:25 | [0] | [25] | same areas both ways |
| r102:1 → r108:2 | [1] | [3] | destinations only |
| r103:0 → r101:2 | [0] | [2] | same areas both ways |
| r103:1 → r106:0 | [1] | [0] | same areas both ways |
| r104:0 → r107:0 | [0] | [0] | same areas both ways |
| r105:0 → r107:1 | [0] | [1] | same areas both ways |
| r105:1 → r101:1 | [1] | [1] | same areas both ways |
| r106:0 → r103:1 | [0] | [1] | same areas both ways |
| r106:3 → r106:3 | [] | [] | not matched both ways |
| r107:0 → r104:0 | [0] | [0] | same areas both ways |
| r107:1 → r105:0 | [1] | [0] | same areas both ways |
| r108:1 → r109:0 | [1] | [0] | same areas both ways |
| r108:2 → r102:1 | [3] | [1] | destinations only |
| r109:0 → r108:1 | [0] | [1] | same areas both ways |
| r109:1 → r10a:0 | [1] | [0] | same areas both ways |
| r109:3 → r10e:0 | [3] | [0] | same areas both ways |
| r10a:0 → r109:1 | [0] | [1] | same areas both ways |
| r10a:1 → r10b:0 | [1] | [0] | same areas both ways |
| r10b:0 → r10a:1 | [0] | [1] | same areas both ways |
| r10b:6 → r10b:6 | [] | [] | not matched both ways |
| r10c:0 → r11b:1 | [0] | [1] | same areas both ways |
| r10c:2 → r10e:2 | [2] | [2] | same areas both ways |
| r10d:0 → r11b:2 | [0] | [2] | same areas both ways |
| r10e:0 → r109:3 | [0] | [3] | same areas both ways |
| r10e:1 → r119:6 | [1] | [6] | same areas both ways |
| r10e:2 → r10c:2 | [2] | [2] | same areas both ways |
| r10f:0 → r11d:1 | [0] | [1] | same areas both ways |
| r10f:1 → r11f:0 | [1] | [0] | same areas both ways |
| r10f:2 → r200:2 | [2] | [2] | same areas both ways |
| r10f:3 → r11e:1 | [3] | [1] | same areas both ways |
| r111:20 → r112:0 | [25] | [0] | destinations only |
| r111:2 → r113:0 | [2] | [0] | same areas both ways |
| r112:0 → r111:20 | [0] | [25] | destinations only |
| r112:1 → r118:3 | [1] | [3] | same areas both ways |
| r113:0 → r111:2 | [0] | [2] | same areas both ways |
| r113:2 → r11c:0 | [2] | [0] | same areas both ways |
| r117:0 → r118:4 | [0, 11] | [0, 4] | same areas both ways |
| r117:11 → r118:0 | [0, 11] | [0, 4] | same areas both ways |
| r118:0 → r117:11 | [0, 4] | [0, 11] | same areas both ways |
| r118:1 → r119:0 | [1] | [0] | same areas both ways |
| r118:3 → r112:1 | [3] | [1] | same areas both ways |
| r118:4 → r117:0 | [0, 4] | [0, 11] | same areas both ways |
| r119:0 → r118:1 | [0] | [1] | same areas both ways |
| r119:1 → r11a:0 | [1] | [0] | same areas both ways |
| r119:6 → r10e:1 | [6] | [1] | same areas both ways |
| r11a:0 → r119:1 | [0] | [1] | same areas both ways |
| r11a:1 → r11b:0 | [1] | [0] | same areas both ways |
| r11b:0 → r11a:1 | [0] | [1] | same areas both ways |
| r11b:1 → r10c:0 | [1] | [0] | same areas both ways |
| r11b:2 → r10d:0 | [2] | [0] | same areas both ways |
| r11c:0 → r113:2 | [0] | [2] | same areas both ways |
| r11c:1 → r11d:0 | [1] | [0] | same areas both ways |
| r11c:2 → r11e:0 | [2] | [0] | same areas both ways |
| r11d:0 → r11c:1 | [0] | [1] | same areas both ways |
| r11d:1 → r10f:0 | [1] | [0] | same areas both ways |
| r11e:0 → r11c:2 | [0] | [2] | same areas both ways |
| r11e:1 → r10f:3 | [1] | [3] | same areas both ways |
| r11f:0 → r10f:1 | [0] | [1] | same areas both ways |
| r200:1 → r202:0 | [1] | [0] | same areas both ways |
| r200:2 → r10f:2 | [2] | [2] | same areas both ways |
| r200:9 → r200:9 | [9] | [9] | same areas both ways |
| r201:25 → r210:2 | [25] | [2] | same areas both ways |
| r201:33 → r219:0 | [33] | [0] | same areas both ways |
| r201:6 → r203:1 | [6] | [1] | same areas both ways |
| r201:7 → r208:0 | [7] | [0] | same areas both ways |
| r202:0 → r200:1 | [0] | [1] | same areas both ways |
| r202:1 → r207:0 | [1] | [0] | same areas both ways |
| r203:0 → r207:1 | [0] | [1] | same areas both ways |
| r203:1 → r201:6 | [1] | [6] | same areas both ways |
| r204:0 → r208:1 | [0] | [1] | same areas both ways |
| r204:1 → r205:1 | [1, 3] | [0, 1] | same areas both ways |
| r204:24 → r22c:3 | [24] | [3] | same areas both ways |
| r204:3 → r205:0 | [1, 3] | [0, 1] | same areas both ways |
| r204:4 → r209:1 | [4] | [1] | same areas both ways |
| r205:0 → r204:3 | [0, 1] | [1, 3] | same areas both ways |
| r205:1 → r204:1 | [0, 1] | [1, 3] | same areas both ways |
| r206:5 → r20f:2 | [5] | [2] | same areas both ways |
| r206:6 → r20d:16 | [0, 1, 2, 6] | [16] | same areas both ways |
| r206:7 → r210:1 | [7] | [1] | same areas both ways |
| r207:0 → r202:1 | [0] | [1] | same areas both ways |
| r207:1 → r203:0 | [1] | [0] | same areas both ways |
| r208:0 → r201:7 | [0] | [7] | same areas both ways |
| r208:1 → r204:0 | [1] | [0] | same areas both ways |
| r209:0 → r20a:0 | [0] | [0] | same areas both ways |
| r209:1 → r204:4 | [1] | [4] | same areas both ways |
| r20a:0 → r209:0 | [0] | [0] | same areas both ways |
| r20a:1 → r20c:0 | [1] | [0] | same areas both ways |
| r20a:4 → r20b:1 | [6] | [1] | destinations only |
| r20b:0 → r20c:1 | [0] | [1] | same areas both ways |
| r20b:1 → r20a:4 | [1] | [6] | destinations only |
| r20c:0 → r20a:1 | [0] | [1] | same areas both ways |
| r20c:1 → r20b:0 | [1] | [0] | same areas both ways |
| r20c:2 → r20f:0 | [2] | [0] | same areas both ways |
| r20d:10 → r20e:0 | [10] | [0] | same areas both ways |
| r20d:16 → r206:6 | [16] | [0, 1, 2, 6] | same areas both ways |
| r20d:27 → r20d:27 | [] | [] | not matched both ways |
| r20e:0 → r20d:10 | [0] | [10] | same areas both ways |
| r20f:0 → r20c:2 | [0] | [2] | same areas both ways |
| r20f:2 → r206:5 | [2] | [5] | same areas both ways |
| r210:0 → r222:0 | [0] | [0] | same areas both ways |
| r210:1 → r206:7 | [1] | [7] | same areas both ways |
| r210:2 → r201:25 | [2] | [25] | same areas both ways |
| r210:3 → r210:4 | [3, 4] | [3, 4] | same areas both ways |
| r210:4 → r210:3 | [3, 4] | [3, 4] | same areas both ways |
| r211:0 → r213:0 | [0] | [0] | same areas both ways |
| r211:11 → r22c:4 | [11] | [4] | same areas both ways |
| r211:1 → r212:0 | [1] | [0] | same areas both ways |
| r211:2 → r219:1 | [2] | [1] | same areas both ways |
| r211:3 → r216:0 | [3] | [0] | same areas both ways |
| r212:0 → r211:1 | [0] | [1] | same areas both ways |
| r213:0 → r211:0 | [0] | [0] | same areas both ways |
| r213:1 → r214:0 | [1] | [0] | same areas both ways |
| r214:0 → r213:1 | [0] | [1] | same areas both ways |
| r214:1 → r218:0 | [1] | [0] | same areas both ways |
| r214:2 → r217:0 | [2, 3, 8] | [0, 1, 7] | same areas both ways |
| r214:3 → r217:1 | [2, 3, 8] | [0, 1, 7] | same areas both ways |
| r215:0 → r218:1 | [0] | [1] | same areas both ways |
| r216:0 → r211:3 | [0] | [3] | same areas both ways |
| r217:0 → r214:2 | [0, 1, 7] | [2, 3, 8] | same areas both ways |
| r217:1 → r214:3 | [0, 1, 7] | [2, 3, 8] | same areas both ways |
| r218:0 → r214:1 | [0] | [1] | same areas both ways |
| r218:1 → r215:0 | [1] | [0] | same areas both ways |
| r219:0 → r201:33 | [0] | [33] | same areas both ways |
| r219:1 → r211:2 | [1] | [2] | same areas both ways |
| r219:2 → r219:3 | [2, 3] | [2, 3] | same areas both ways |
| r219:3 → r219:2 | [2, 3] | [2, 3] | same areas both ways |
| r21a:0 → r225:6 | [0] | [6] | same areas both ways |
| r21a:1 → r21b:0 | [1] | [0] | same areas both ways |
| r21a:1 → r21b:0 | [1] | [0] | same areas both ways |
| r21b:0 → r21a:1 | [0] | [1] | same areas both ways |
| r21b:1 → r225:8 | [1] | [8] | same areas both ways |
| r21d:11 → r224:1 | [11] | [1] | same areas both ways |
| r21d:24 → r225:0 | [12] | [0] | destinations only |
| r220:0 → r221:15 | [0] | [15] | same areas both ways |
| r220:1 → r223:0 | [1] | [0] | same areas both ways |
| r220:4 → r22c:5 | [4] | [5] | same areas both ways |
| r221:15 → r220:0 | [15] | [0] | same areas both ways |
| r221:27 → r229:2 | [0] | [2] | destinations only |
| r222:0 → r210:0 | [0] | [0] | same areas both ways |
| r223:0 → r220:1 | [0] | [1] | same areas both ways |
| r223:15 → r224:0 | [15] | [0] | same areas both ways |
| r224:0 → r223:15 | [0] | [15] | same areas both ways |
| r224:1 → r21d:11 | [1] | [11] | same areas both ways |
| r225:0 → r21d:12 | [0] | [12] | same areas both ways |
| r225:18 → r226:0 | [1] | [] | not matched both ways |
| r225:1 → r226:0 | [1] | [] | not matched both ways |
| r225:6 → r21a:0 | [6] | [0] | same areas both ways |
| r225:8 → r21b:1 | [8] | [1] | same areas both ways |
| r227:21 → r226:1 | [] | [1] | not matched both ways |
| r227:7 → r228:1 | [7] | [3] | destinations only |
| r228:1 → r227:7 | [3] | [7] | destinations only |
| r228:2 → r22a:0 | [4] | [0] | destinations only |
| r229:2 → r221:0 | [2] | [0] | same areas both ways |
| r22a:0 → r228:2 | [0] | [4] | destinations only |
| r22a:4 → r22a:5 | [4, 5] | [4, 5] | same areas both ways |
| `r22a_5_return.txt` | — | — | empty header |
| r22c:3 → r204:24 | [3] | [24] | same areas both ways |
| r22c:4 → r211:11 | [4] | [11] | same areas both ways |
| r22c:5 → r220:4 | [5] | [4] | same areas both ways |
| r22c:6 → r305:5 | [6] | [5] | same areas both ways |
| r22c:8 → r31d:8 | [8] | [8] | same areas both ways |
| r300:0 → r301:0 | [0] | [0] | same areas both ways |
| r301:0 → r300:0 | [0] | [0] | same areas both ways |
| r301:1 → r303:0 | [1] | [0] | same areas both ways |
| r303:0 → r301:1 | [0] | [1] | same areas both ways |
| r303:1 → r304:0 | [1] | [0] | same areas both ways |
| r303:2 → r306:0 | [2] | [0] | same areas both ways |
| r304:0 → r303:1 | [0] | [1] | same areas both ways |
| r304:1 → r305:0 | [1] | [0] | same areas both ways |
| r305:0 → r304:1 | [0] | [1] | same areas both ways |
| r305:1 → r306:1 | [1] | [1] | same areas both ways |
| r305:5 → r22c:6 | [5] | [6] | same areas both ways |
| r306:0 → r303:2 | [0] | [2] | same areas both ways |
| r306:1 → r305:1 | [1] | [1] | same areas both ways |
| r306:3 → r307:0 | [3] | [0] | same areas both ways |
| r306:4 → r308:0 | [4] | [0] | same areas both ways |
| r306:5 → r30b:0 | [5] | [0] | same areas both ways |
| r307:0 → r306:3 | [0] | [3] | same areas both ways |
| r308:0 → r306:4 | [0] | [4] | same areas both ways |
| r309:0 → r30e:1 | [0] | [1] | same areas both ways |
| r309:1 → r30a:0 | [1] | [0] | same areas both ways |
| r30a:0 → r309:1 | [0] | [1] | same areas both ways |
| r30b:0 → r306:5 | [0] | [5] | same areas both ways |
| r30b:1 → r30c:0 | [1] | [0] | same areas both ways |
| r30c:0 → r30b:1 | [0] | [1] | same areas both ways |
| r30c:1 → r30e:0 | [1] | [0] | same areas both ways |
| r30d:0 → r311:0 | [0] | [0] | same areas both ways |
| r30d:1 → r30f:1 | [1] | [1] | same areas both ways |
| r30d:26 → r312:26 | [28] | [28] | destinations only |
| r30e:0 → r30c:1 | [0] | [1] | same areas both ways |
| r30e:1 → r309:0 | [1] | [0] | same areas both ways |
| r30f:1 → r30d:1 | [1] | [1] | same areas both ways |
| r310:4 → r311:8 | [4] | [8] | same areas both ways |
| r311:0 → r30d:0 | [0] | [0] | same areas both ways |
| r311:8 → r310:4 | [8] | [4] | same areas both ways |
| r312:26 → r30d:26 | [28] | [28] | destinations only |
| r315:0 → r316:0 | [0] | [0] | same areas both ways |
| r315:0 → r30f:0 | [] | [0] | not matched both ways |
| r316:0 → r315:0 | [0] | [0] | same areas both ways |
| r316:1 → r317:0 | [1] | [0] | same areas both ways |
| r317:0 → r316:1 | [0] | [1] | same areas both ways |
| r317:1 → r318:0 | [1] | [0] | same areas both ways |
| r318:0 → r317:1 | [0] | [1] | same areas both ways |
| r318:16 → r31a:3 | [] | [] | not matched both ways |
| r31a:1 → r31b:0 | [1] | [0] | same areas both ways |
| r31a:3 → r318:16 | [] | [] | not matched both ways |
| r31b:0 → r31a:1 | [0] | [1] | same areas both ways |
| r31b:1 → r31d:4 | [1] | [4] | same areas both ways |
| r31c:0 → r320:0 | [0] | [0] | same areas both ways |
| r31c:1 → r31d:5 | [1] | [5] | same areas both ways |
| r31d:4 → r31b:1 | [4] | [1] | same areas both ways |
| r31d:5 → r31c:1 | [5] | [1] | same areas both ways |
| r31d:8 → r22c:8 | [8] | [8] | same areas both ways |
| r320:0 → r31c:0 | [0] | [0] | same areas both ways |
| r320:1 → r321:0 | [1] | [0] | same areas both ways |
| r321:0 → r320:1 | [0] | [1] | same areas both ways |
| r321:1 → r325:0 | [1] | [0] | same areas both ways |
| r324:0 → r324:0 | [] | [] | not matched both ways |
| r324:1 → r324:1 | [] | [] | not matched both ways |
| r325:0 → r321:1 | [0] | [1] | same areas both ways |
| r325:1 → r326:7 | [1] | [0] | destinations only |
| r326:1 → r327:0 | [1] | [0] | same areas both ways |
| r326:7 → r325:1 | [0] | [1] | destinations only |
| r327:0 → r326:1 | [0] | [1] | same areas both ways |
| r327:1 → r329:0 | [1] | [0] | same areas both ways |
| r328:0 → r328:0 | [] | [] | not matched both ways |
| r328:1 → r328:1 | [] | [] | not matched both ways |
| r329:0 → r327:1 | [0] | [1] | same areas both ways |
| r329:1 → r330:0 | [2, 3] | [0, 1] | destinations only |
| r329:2 → r330:1 | [2, 3] | [0, 1] | same areas both ways |
| r330:0 → r329:1 | [0, 1] | [2, 3] | destinations only |
| r330:1 → r329:2 | [0, 1] | [2, 3] | same areas both ways |
| r330:2 → r331:0 | [2] | [0] | same areas both ways |
| r331:0 → r330:2 | [0] | [2] | same areas both ways |
| r331:1 → r332:0 | [1] | [0] | same areas both ways |
| r332:0 → r331:1 | [0] | [1] | same areas both ways |
| r40e:0 → r40d:1 | [0] | [1] | same areas both ways |
