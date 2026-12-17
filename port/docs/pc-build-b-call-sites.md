# Build B: direct application call sites

One entry per method body with an explicit call, construction or function pointer to another MethodDef in the embedded app. Format: caller row/name → hex IL offset: target row/name. Order is instruction layout, **not** an execution trace. Excludes framework calls, generic MethodSpec indirection, implicit dispatch and reflection. Repeated sites are intentional. See [control sites](pc-build-b-control-sites.md) for exact setting references.

### 11 `ParseRoomFile`

`0: 37 .ctor`, `8: 34 set_FilePath`, `1b: 32 set_RoomName`, `88: 30 .ctor`, `b8: 15 set_EventId`, `100: 29 set_RawBlock`, `12a: 12 ParseDouble`, `130: 17 set_DestinationPoint_X`, `14c: 12 ParseDouble`, `152: 19 set_DestinationPoint_Y`, `16e: 12 ParseDouble`, `174: 21 set_DestinationPoint_Z`, `18d: 12 ParseDouble`, `193: 23 set_DestinationFacingAngle`, `1ac: 13 ParseHex`, `1b1: 25 set_DestinationStage`, `1ca: 13 ParseHex`, `1cf: 27 set_DestinationRoom`, `1f5: 35 get_DoorTriggers`

### 64 `.ctor`

`7: 71 InitializeComponent`, `14: 66 CenterButton`, `26: 67 CenterLabel`

### 71 `InitializeComponent`

`c8: 69 okButton_Click_1`, `16c: 65 closeTimer_Tick`

### 75 `CopyLog`

`11: 74 Log`, `25: 74 Log`, `35: 74 Log`, `68: 74 Log`

### 99 `.cctor`

`695: 89 .ctor`, `6bd: 86 set_EligibleDestinationEvents`, `6e5: 88 set_EligibleSourceEvents`, `6f5: 89 .ctor`, `71d: 86 set_EligibleDestinationEvents`, `745: 88 set_EligibleSourceEvents`, `755: 89 .ctor`, `77d: 86 set_EligibleDestinationEvents`, `7b4: 88 set_EligibleSourceEvents`, `7c4: 89 .ctor`, `7ec: 86 set_EligibleDestinationEvents`, `822: 88 set_EligibleSourceEvents`, `832: 89 .ctor`, `85a: 86 set_EligibleDestinationEvents`, `891: 88 set_EligibleSourceEvents`, `8a1: 89 .ctor`, `8c9: 86 set_EligibleDestinationEvents`, `8f1: 88 set_EligibleSourceEvents`, `901: 89 .ctor`, `929: 86 set_EligibleDestinationEvents`, `951: 88 set_EligibleSourceEvents`, `961: 89 .ctor`, `989: 86 set_EligibleDestinationEvents`, `9dc: 88 set_EligibleSourceEvents`, `9ec: 89 .ctor`, `a14: 86 set_EligibleDestinationEvents`, `a3d: 88 set_EligibleSourceEvents`, `a4d: 89 .ctor`, `a75: 86 set_EligibleDestinationEvents`, `a9e: 88 set_EligibleSourceEvents`, `aae: 89 .ctor`, `ae4: 86 set_EligibleDestinationEvents`, `b1a: 88 set_EligibleSourceEvents`, `b2a: 89 .ctor`, `b52: 86 set_EligibleDestinationEvents`, `b89: 88 set_EligibleSourceEvents`, `b99: 89 .ctor`, `bc1: 86 set_EligibleDestinationEvents`, `be9: 88 set_EligibleSourceEvents`, `bf9: 89 .ctor`, `c21: 86 set_EligibleDestinationEvents`, `c49: 88 set_EligibleSourceEvents`, `c59: 89 .ctor`, `c81: 86 set_EligibleDestinationEvents`, `cb7: 88 set_EligibleSourceEvents`, `cc7: 89 .ctor`, `cef: 86 set_EligibleDestinationEvents`, `d25: 88 set_EligibleSourceEvents`, `d35: 89 .ctor`, `d5d: 86 set_EligibleDestinationEvents`, `d85: 88 set_EligibleSourceEvents`, `d95: 89 .ctor`, `dbe: 86 set_EligibleDestinationEvents`, `df6: 88 set_EligibleSourceEvents`, `e06: 89 .ctor`, `e2f: 86 set_EligibleDestinationEvents`, `e58: 88 set_EligibleSourceEvents`, `e68: 89 .ctor`, `e90: 86 set_EligibleDestinationEvents`, `eb8: 88 set_EligibleSourceEvents`, `ec8: 89 .ctor`, `ef0: 86 set_EligibleDestinationEvents`, `f18: 88 set_EligibleSourceEvents`, `f28: 89 .ctor`, `f50: 86 set_EligibleDestinationEvents`, `f95: 88 set_EligibleSourceEvents`, `fa5: 89 .ctor`, `fcd: 86 set_EligibleDestinationEvents`, `ff5: 88 set_EligibleSourceEvents`, `1005: 89 .ctor`, `102d: 86 set_EligibleDestinationEvents`, `1055: 88 set_EligibleSourceEvents`, `1065: 89 .ctor`, `108d: 86 set_EligibleDestinationEvents`, `10b5: 88 set_EligibleSourceEvents`, `10c5: 89 .ctor`, `10ed: 86 set_EligibleDestinationEvents`, `1115: 88 set_EligibleSourceEvents`, `1125: 89 .ctor`, `115b: 86 set_EligibleDestinationEvents`, `1191: 88 set_EligibleSourceEvents`, `11a1: 89 .ctor`, `11c9: 86 set_EligibleDestinationEvents`, `11f1: 88 set_EligibleSourceEvents`, `1201: 89 .ctor`, `1229: 86 set_EligibleDestinationEvents`, `1251: 88 set_EligibleSourceEvents`, `1261: 89 .ctor`, `1289: 86 set_EligibleDestinationEvents`, `12bf: 88 set_EligibleSourceEvents`, `12cf: 89 .ctor`, `12f7: 86 set_EligibleDestinationEvents`, `131f: 88 set_EligibleSourceEvents`, `132f: 89 .ctor`, `1357: 86 set_EligibleDestinationEvents`, `137f: 88 set_EligibleSourceEvents`, `138f: 89 .ctor`, `13b7: 86 set_EligibleDestinationEvents`, `13df: 88 set_EligibleSourceEvents`, `13ef: 89 .ctor`, `1417: 86 set_EligibleDestinationEvents`, `143f: 88 set_EligibleSourceEvents`, `144f: 89 .ctor`, `1477: 86 set_EligibleDestinationEvents`, `149f: 88 set_EligibleSourceEvents`, `14af: 89 .ctor`, `14d7: 86 set_EligibleDestinationEvents`, `14ff: 88 set_EligibleSourceEvents`, `150f: 89 .ctor`, `1537: 86 set_EligibleDestinationEvents`, `156e: 88 set_EligibleSourceEvents`, `157e: 89 .ctor`, `15a6: 86 set_EligibleDestinationEvents`, `15ce: 88 set_EligibleSourceEvents`, `15de: 89 .ctor`, `1606: 86 set_EligibleDestinationEvents`, `162e: 88 set_EligibleSourceEvents`, `163e: 89 .ctor`, `1666: 86 set_EligibleDestinationEvents`, `168e: 88 set_EligibleSourceEvents`, `169e: 89 .ctor`, `16c6: 86 set_EligibleDestinationEvents`, `16ee: 88 set_EligibleSourceEvents`, `16fe: 89 .ctor`, `1726: 86 set_EligibleDestinationEvents`, `174e: 88 set_EligibleSourceEvents`, `1768: 89 .ctor`, `1790: 86 set_EligibleDestinationEvents`, `17b8: 88 set_EligibleSourceEvents`, `17c8: 89 .ctor`, `17f0: 86 set_EligibleDestinationEvents`, `1818: 88 set_EligibleSourceEvents`, `1828: 89 .ctor`, `1850: 86 set_EligibleDestinationEvents`, `1878: 88 set_EligibleSourceEvents`, `1888: 89 .ctor`, `18b0: 86 set_EligibleDestinationEvents`, `18d8: 88 set_EligibleSourceEvents`, `18e8: 89 .ctor`, `1910: 86 set_EligibleDestinationEvents`, `1938: 88 set_EligibleSourceEvents`, `1948: 89 .ctor`, `1970: 86 set_EligibleDestinationEvents`, `1998: 88 set_EligibleSourceEvents`, `19a8: 89 .ctor`, `19d0: 86 set_EligibleDestinationEvents`, `19f8: 88 set_EligibleSourceEvents`, `1a08: 89 .ctor`, `1a30: 86 set_EligibleDestinationEvents`, `1a58: 88 set_EligibleSourceEvents`, `1a68: 89 .ctor`, `1a90: 86 set_EligibleDestinationEvents`, `1ab8: 88 set_EligibleSourceEvents`, `1ac8: 89 .ctor`, `1af0: 86 set_EligibleDestinationEvents`, `1b18: 88 set_EligibleSourceEvents`, `1b28: 89 .ctor`, `1b50: 86 set_EligibleDestinationEvents`, `1b78: 88 set_EligibleSourceEvents`, `1b88: 89 .ctor`, `1bb0: 86 set_EligibleDestinationEvents`, `1bd8: 88 set_EligibleSourceEvents`, `1be8: 89 .ctor`, `1c10: 86 set_EligibleDestinationEvents`, `1c38: 88 set_EligibleSourceEvents`, `1c48: 89 .ctor`, `1c70: 86 set_EligibleDestinationEvents`, `1c98: 88 set_EligibleSourceEvents`, `1ca8: 89 .ctor`, `1cd1: 86 set_EligibleDestinationEvents`, `1cfa: 88 set_EligibleSourceEvents`, `1d0a: 89 .ctor`, `1d32: 86 set_EligibleDestinationEvents`, `1d5a: 88 set_EligibleSourceEvents`, `1d6a: 89 .ctor`, `1d92: 86 set_EligibleDestinationEvents`, `1dba: 88 set_EligibleSourceEvents`, `1dca: 89 .ctor`, `1df3: 86 set_EligibleDestinationEvents`, `1e1c: 88 set_EligibleSourceEvents`

### 118 `.ctor`

`8: 101 set_EventNumber`, `f: 103 set_TriggerType`, `1b: 105 set_RawData`, `21: 119 ParseDestinationData`

### 119 `ParseDestinationData`

`c: 104 get_RawData`, `bb: 107 set_DestinationPoint_X`, `c5: 109 set_DestinationPoint_Y`, `cf: 111 set_DestinationPoint_Z`, `d9: 113 set_DestinationFacingAngle`, `e3: 115 set_DestinationStage`, `ed: 117 set_DestinationRoom`

### 120 `UpdateIdentifiersAndDestination`

`8: 104 get_RawData`, `27: 104 get_RawData`, `33: 106 get_DestinationPoint_X`, `55: 104 get_RawData`, `61: 108 get_DestinationPoint_Y`, `83: 104 get_RawData`, `8f: 110 get_DestinationPoint_Z`, `ae: 104 get_RawData`, `ba: 112 get_DestinationFacingAngle`, `d9: 104 get_RawData`, `e5: 114 get_DestinationStage`, `104: 104 get_RawData`, `110: 116 get_DestinationRoom`, `125: 104 get_RawData`

### 147 `.ctor`

`13: 122 set_FileName`, `40: 124 set_RoomId`, `4b: 126 set_HeaderData`, `56: 128 set_Triggers`, `61: 130 set_AvailableDoors`, `6c: 132 set_UsedDoors`, `73: 136 set_IsOneWayRoom`, `7a: 138 set_IsSingleDoorRoom`, `81: 140 set_IsSecondaryExclusiveOneWay`

### 148 `Parse`

`1: 121 get_FileName`, `13: 121 get_FileName`, `1d: 74 Log`, `24: 121 get_FileName`, `39: 125 get_HeaderData`, `114: 118 .ctor`, `11c: 127 get_Triggers`, `12a: 102 get_TriggerType`, `13e: 149 IsTriggerEventAllowedByRestrictions`, `146: 129 get_AvailableDoors`

### 149 `IsTriggerEventAllowedByRestrictions`

`6: 123 get_RoomId`, `18: 123 get_RoomId`, `22: 87 get_EligibleSourceEvents`, `3a: 123 get_RoomId`, `4c: 123 get_RoomId`, `57: 87 get_EligibleSourceEvents`, `6a: 85 get_EligibleDestinationEvents`, `87: 123 get_RoomId`

### 150 `FindTriggerByEventNumber`

`0: 541 .ctor`, `e: 127 get_Triggers`, `14: 542 <FindTriggerByEventNumber>b__0`

### 151 `WriteToFile`

`8: 125 get_HeaderData`, `13: 127 get_Triggers`, `29: 120 UpdateIdentifiersAndDestination`, `30: 104 get_RawData`

### 161 `SetMainPathLength`

`8: 160 set_MainPathLength`

### 162 `SetMaxStraightPaths`

`8: 156 set_MaxStraightPaths`

### 164 `ApplyDependencyCleanup`

`5: 74 Log`, `35: 543 get_RequiredRoomId`, `3d: 545 get_DependentRoomId`, `44: 547 get_DoorIdToBlock`, `80: 153 get_Rooms`, `93: 594 .ctor`, `d0: 74 Log`, `d9: 129 get_AvailableDoors`, `e0: 595 <ApplyDependencyCleanup>b__0`, `f8: 129 get_AvailableDoors`, `150: 74 Log`, `176: 74 Log`, `1a3: 153 get_Rooms`, `1d1: 74 Log`, `1da: 129 get_AvailableDoors`, `1e8: 129 get_AvailableDoors`, `23d: 74 Log`, `2a3: 74 Log`

### 165 `SelectEligibleDoor`

`0: 596 .ctor`, `15: 123 get_RoomId`, `23: 129 get_AvailableDoors`, `29: 597 <SelectEligibleDoor>b__0`, `40: 135 get_IsOneWayRoom`, `4a: 598 .ctor`, `55: 87 get_EligibleSourceEvents`, `5d: 85 get_EligibleDestinationEvents`, `80: 599 <SelectEligibleDoor>b__1`

### 166 `LoadFiles`

`c: 147 .ctor`, `13: 148 Parse`, `1a: 136 set_IsOneWayRoom`, `21: 138 set_IsSingleDoorRoom`, `29: 140 set_IsSecondaryExclusiveOneWay`, `2f: 123 get_RoomId`, `3a: 153 get_Rooms`, `40: 123 get_RoomId`, `50: 137 get_IsSingleDoorRoom`, `60: 123 get_RoomId`, `6d: 153 get_Rooms`, `73: 123 get_RoomId`, `97: 123 get_RoomId`, `b0: 121 get_FileName`, `cd: 74 Log`, `f0: 123 get_RoomId`, `109: 121 get_FileName`, `126: 74 Log`, `131: 139 get_IsSecondaryExclusiveOneWay`, `1d8: 123 get_RoomId`, `1e7: 123 get_RoomId`, `1f4: 153 get_Rooms`, `1fa: 123 get_RoomId`, `21e: 123 get_RoomId`, `237: 121 get_FileName`, `254: 74 Log`, `277: 123 get_RoomId`, `290: 121 get_FileName`, `2ad: 74 Log`, `2b8: 135 get_IsOneWayRoom`, `2c8: 123 get_RoomId`, `2d5: 153 get_Rooms`, `2db: 123 get_RoomId`, `2ff: 123 get_RoomId`, `318: 121 get_FileName`, `335: 74 Log`, `358: 123 get_RoomId`, `371: 121 get_FileName`, `38e: 74 Log`, `39e: 123 get_RoomId`, `3ab: 153 get_Rooms`, `3b1: 123 get_RoomId`, `3d5: 123 get_RoomId`, `3ee: 121 get_FileName`, `40b: 74 Log`, `42e: 123 get_RoomId`, `447: 121 get_FileName`, `464: 74 Log`, `484: 123 get_RoomId`, `49d: 121 get_FileName`, `4ba: 74 Log`

### 167 `ForceMirrorLinks`

`5: 74 Log`, `22: 600 .ctor`, `3e: 153 get_Rooms`, `5d: 74 Log`, `69: 129 get_AvailableDoors`, `6f: 601 <ForceMirrorLinks>b__0`, `cf: 74 Log`, `126: 172 GetReturnDestinationData`, `184: 74 Log`, `19c: 107 set_DestinationPoint_X`, `1af: 109 set_DestinationPoint_Y`, `1c2: 111 set_DestinationPoint_Z`, `1d5: 113 set_DestinationFacingAngle`, `1e8: 115 set_DestinationStage`, `1fb: 117 set_DestinationRoom`, `202: 129 get_AvailableDoors`, `286: 74 Log`

### 168 `LoadRoomData`

`1: 153 get_Rooms`, `73: 74 Log`, `7d: 166 LoadFiles`, `89: 74 Log`, `f6: 74 Log`, `100: 166 LoadFiles`, `10c: 74 Log`, `179: 74 Log`, `183: 166 LoadFiles`, `18f: 74 Log`, `1fd: 74 Log`, `208: 166 LoadFiles`, `214: 74 Log`, `232: 153 get_Rooms`, `254: 74 Log`

### 170 `GetTriggerIdentifier`

`20: 100 get_EventNumber`

### 171 `CreateReturnFiles`

`0: 602 .ctor`, `2d: 74 Log`, `3e: 153 get_Rooms`, `53: 603 .ctor`, `73: 127 get_Triggers`, `94: 123 get_RoomId`, `9b: 170 GetTriggerIdentifier`, `ad: 123 get_RoomId`, `bf: 100 get_EventNumber`, `e9: 123 get_RoomId`, `103: 100 get_EventNumber`, `114: 74 Log`, `138: 74 Log`, `144: 102 get_TriggerType`, `158: 604 .ctor`, `16c: 114 get_DestinationStage`, `173: 116 get_DestinationRoom`, `178: 169 GetRoomIdFromStageAndRoomHex`, `18c: 153 get_Rooms`, `1a6: 74 Log`, `1cd: 127 get_Triggers`, `1d4: 605 <CreateReturnFiles>b__0`, `233: 100 get_EventNumber`, `244: 74 Log`, `2b1: 74 Log`, `2bc: 127 get_Triggers`, `2c3: 606 <CreateReturnFiles>b__1`, `2fc: 170 GetTriggerIdentifier`, `320: 123 get_RoomId`, `33a: 100 get_EventNumber`, `388: 123 get_RoomId`, `3a2: 100 get_EventNumber`, `3bc: 123 get_RoomId`, `3d6: 100 get_EventNumber`, `40a: 106 get_DestinationPoint_X`, `421: 108 get_DestinationPoint_Y`, `438: 110 get_DestinationPoint_Z`, `44f: 112 get_DestinationFacingAngle`, `466: 114 get_DestinationStage`, `47d: 116 get_DestinationRoom`, `4aa: 106 get_DestinationPoint_X`, `4c1: 108 get_DestinationPoint_Y`, `4d8: 110 get_DestinationPoint_Z`, `4ef: 112 get_DestinationFacingAngle`, `506: 114 get_DestinationStage`, `51d: 116 get_DestinationRoom`, `548: 74 Log`, `59b: 74 Log`, `5d9: 153 get_Rooms`

### 173 `CreateTwoWayLink`

`1: 153 get_Rooms`, `11: 153 get_Rooms`, `65: 74 Log`, `6d: 150 FindTriggerByEventNumber`, `76: 150 FindTriggerByEventNumber`, `87: 74 Log`, `100: 172 GetReturnDestinationData`, `14c: 172 GetReturnDestinationData`, `190: 74 Log`, `1e5: 74 Log`, `231: 74 Log`, `244: 107 set_DestinationPoint_X`, `256: 109 set_DestinationPoint_Y`, `268: 111 set_DestinationPoint_Z`, `27a: 113 set_DestinationFacingAngle`, `28c: 115 set_DestinationStage`, `29e: 117 set_DestinationRoom`, `341: 104 get_RawData`, `36d: 104 get_RawData`, `39c: 107 set_DestinationPoint_X`, `3ae: 109 set_DestinationPoint_Y`, `3c0: 111 set_DestinationPoint_Z`, `3d2: 113 set_DestinationFacingAngle`, `3e4: 115 set_DestinationStage`, `3f6: 117 set_DestinationRoom`, `421: 104 get_RawData`

### 174 `CreateShuffledPath`

`0: 607 .ctor`, `2f: 153 get_Rooms`, `47: 552 <CreateShuffledPath>b__48_0`, `81: 159 get_MainPathLength`, `8a: 159 get_MainPathLength`, `ef: 163 GetCriticalStraightPathSourceRooms`, `f5: 608 <CreateShuffledPath>b__3`, `113: 553 <CreateShuffledPath>b__48_4`, `1c4: 123 get_RoomId`, `1d3: 74 Log`, `21b: 554 <CreateShuffledPath>b__48_1`, `28e: 74 Log`, `2ba: 609 <CreateShuffledPath>b__5`, `2cb: 610 <CreateShuffledPath>b__6`, `2dc: 611 <CreateShuffledPath>b__7`, `338: 612 <CreateShuffledPath>b__8`, `39a: 123 get_RoomId`, `3a9: 74 Log`, `3b5: 74 Log`, `404: 153 get_Rooms`, `45e: 153 get_Rooms`, `47a: 123 get_RoomId`, `489: 74 Log`, `491: 123 get_RoomId`, `4b5: 618 .ctor`, `4d4: 153 get_Rooms`, `4e9: 129 get_AvailableDoors`, `4f0: 619 <CreateShuffledPath>b__9`, `508: 129 get_AvailableDoors`, `517: 133 get_BlockedDoors`, `544: 90 get_ExitEvent`, `576: 74 Log`, `58e: 74 Log`, `594: 153 get_Rooms`, `5a0: 94 get_DestinationRoom`, `5b3: 129 get_AvailableDoors`, `5ba: 620 <CreateShuffledPath>b__10`, `5d2: 129 get_AvailableDoors`, `5e1: 133 get_BlockedDoors`, `640: 123 get_RoomId`, `672: 74 Log`, `695: 153 get_Rooms`, `6b5: 123 get_RoomId`, `6c6: 74 Log`, `710: 74 Log`, `71a: 626 .ctor`, `735: 129 get_AvailableDoors`, `74d: 123 get_RoomId`, `75f: 153 get_Rooms`, `766: 94 get_DestinationRoom`, `77a: 123 get_RoomId`, `789: 123 get_RoomId`, `7b7: 123 get_RoomId`, `7d1: 90 get_ExitEvent`, `7eb: 123 get_RoomId`, `805: 96 get_DestinationEventToBlock`, `816: 74 Log`, `829: 90 get_ExitEvent`, `82e: 150 FindTriggerByEventNumber`, `840: 96 get_DestinationEventToBlock`, `845: 150 FindTriggerByEventNumber`, `85d: 123 get_RoomId`, `864: 90 get_ExitEvent`, `86b: 123 get_RoomId`, `872: 96 get_DestinationEventToBlock`, `877: 173 CreateTwoWayLink`, `888: 131 get_UsedDoors`, `8a0: 129 get_AvailableDoors`, `8af: 131 get_UsedDoors`, `8bd: 129 get_AvailableDoors`, `8e9: 96 get_DestinationEventToBlock`, `903: 123 get_RoomId`, `920: 74 Log`, `941: 90 get_ExitEvent`, `965: 123 get_RoomId`, `982: 74 Log`, `9eb: 613 <CreateShuffledPath>b__11`, `a23: 627 <CreateShuffledPath>b__12`, `a7e: 614 <CreateShuffledPath>b__15`, `aa1: 631 .ctor`, `ac2: 123 get_RoomId`, `ae6: 123 get_RoomId`, `b03: 74 Log`, `b22: 123 get_RoomId`, `b31: 74 Log`, `b61: 123 get_RoomId`, `b76: 85 get_EligibleDestinationEvents`, `b8b: 85 get_EligibleDestinationEvents`, `b9e: 129 get_AvailableDoors`, `ba5: 632 <CreateShuffledPath>b__16`, `bf2: 74 Log`, `c30: 74 Log`, `c46: 129 get_AvailableDoors`, `c5f: 131 get_UsedDoors`, `c6d: 129 get_AvailableDoors`, `c7c: 131 get_UsedDoors`, `c95: 123 get_RoomId`, `c9c: 100 get_EventNumber`, `ca3: 123 get_RoomId`, `caa: 100 get_EventNumber`, `caf: 173 CreateTwoWayLink`, `cd8: 123 get_RoomId`, `cf2: 100 get_EventNumber`, `d0c: 123 get_RoomId`, `d26: 100 get_EventNumber`, `d37: 74 Log`, `d60: 123 get_RoomId`, `d6f: 123 get_RoomId`, `dc9: 123 get_RoomId`, `dd1: 159 get_MainPathLength`, `de4: 123 get_RoomId`, `e33: 123 get_RoomId`, `e65: 74 Log`, `e80: 123 get_RoomId`, `e8f: 74 Log`, `eaa: 123 get_RoomId`, `ed6: 615 <CreateShuffledPath>b__13`, `f0d: 123 get_RoomId`, `f19: 633 .ctor`, `f31: 123 get_RoomId`, `f41: 87 get_EligibleSourceEvents`, `f4f: 634 <CreateShuffledPath>b__17`, `f77: 123 get_RoomId`, `f86: 74 Log`, `fa5: 123 get_RoomId`, `fb4: 74 Log`, `1010: 123 get_RoomId`, `103a: 123 get_RoomId`, `1059: 135 get_IsOneWayRoom`, `106a: 74 Log`, `107b: 123 get_RoomId`, `108a: 635 .ctor`, `109d: 123 get_RoomId`, `10ad: 85 get_EligibleDestinationEvents`, `10c3: 129 get_AvailableDoors`, `10ca: 636 <CreateShuffledPath>b__18`, `1117: 74 Log`, `1158: 74 Log`, `117c: 129 get_AvailableDoors`, `118f: 123 get_RoomId`, `119f: 628 <CreateShuffledPath>b__19`, `11cb: 123 get_RoomId`, `11da: 74 Log`, `122c: 100 get_EventNumber`, `1249: 74 Log`, `125a: 129 get_AvailableDoors`, `1273: 131 get_UsedDoors`, `1286: 129 get_AvailableDoors`, `129a: 131 get_UsedDoors`, `12b3: 123 get_RoomId`, `12ba: 100 get_EventNumber`, `12c6: 123 get_RoomId`, `12cd: 100 get_EventNumber`, `12d2: 173 CreateTwoWayLink`, `12fb: 123 get_RoomId`, `1315: 100 get_EventNumber`, `1334: 123 get_RoomId`, `134e: 100 get_EventNumber`, `135f: 74 Log`, `1389: 123 get_RoomId`, `13eb: 637 .ctor`, `1401: 153 get_Rooms`, `1432: 638 <CreateShuffledPath>b__20`, `1469: 74 Log`, `14ab: 639 .ctor`, `14e5: 640 <CreateShuffledPath>b__21`, `1510: 153 get_Rooms`, `1525: 129 get_AvailableDoors`, `1534: 137 get_IsSingleDoorRoom`, `153d: 139 get_IsSecondaryExclusiveOneWay`, `15a7: 74 Log`, `15fd: 74 Log`, `1650: 74 Log`, `167d: 641 .ctor`, `16bb: 74 Log`, `16c3: 616 <CreateShuffledPath>b__22`, `16f5: 621 .ctor`, `1711: 129 get_AvailableDoors`, `1725: 642 <CreateShuffledPath>b__23`, `176e: 123 get_RoomId`, `178d: 123 get_RoomId`, `17aa: 74 Log`, `17d6: 129 get_AvailableDoors`, `17dd: 622 <CreateShuffledPath>b__24`, `1804: 123 get_RoomId`, `1813: 74 Log`, `1825: 123 get_RoomId`, `182c: 100 get_EventNumber`, `1838: 123 get_RoomId`, `183f: 100 get_EventNumber`, `1844: 173 CreateTwoWayLink`, `1850: 129 get_AvailableDoors`, `1864: 131 get_UsedDoors`, `1877: 129 get_AvailableDoors`, `188b: 131 get_UsedDoors`, `18b6: 123 get_RoomId`, `18d0: 100 get_EventNumber`, `18ef: 123 get_RoomId`, `1909: 100 get_EventNumber`, `191a: 74 Log`, `1928: 123 get_RoomId`, `197b: 129 get_AvailableDoors`, `198d: 123 get_RoomId`, `199c: 617 <CreateShuffledPath>b__2`, `19cb: 123 get_RoomId`, `19da: 74 Log`, `19e2: 129 get_AvailableDoors`, `19f9: 123 get_RoomId`, `1a08: 74 Log`, `1a15: 123 get_RoomId`, `1a1c: 100 get_EventNumber`, `1a23: 123 get_RoomId`, `1a2a: 100 get_EventNumber`, `1a2f: 173 CreateTwoWayLink`, `1a52: 123 get_RoomId`, `1a6c: 100 get_EventNumber`, `1a86: 123 get_RoomId`, `1aa0: 100 get_EventNumber`, `1ab1: 74 Log`, `1abb: 74 Log`, `1ac5: 74 Log`, `1aec: 129 get_AvailableDoors`, `1aff: 131 get_UsedDoors`, `1b0d: 129 get_AvailableDoors`, `1b1c: 131 get_UsedDoors`, `1b2a: 129 get_AvailableDoors`, `1b4b: 129 get_AvailableDoors`, `1b5a: 131 get_UsedDoors`, `1b80: 123 get_RoomId`, `1b9a: 100 get_EventNumber`, `1bd0: 74 Log`, `1bf5: 123 get_RoomId`, `1c19: 623 .ctor`, `1c40: 94 get_DestinationRoom`, `1ca8: 74 Log`, `1cae: 153 get_Rooms`, `1cba: 624 <CreateShuffledPath>b__25`, `1d07: 74 Log`, `1d0e: 129 get_AvailableDoors`, `1d30: 129 get_AvailableDoors`, `1d3f: 133 get_BlockedDoors`, `1dbe: 74 Log`, `1dc4: 153 get_Rooms`, `1dd9: 129 get_AvailableDoors`, `1de0: 625 <CreateShuffledPath>b__26`, `1df8: 129 get_AvailableDoors`, `1e07: 133 get_BlockedDoors`, `1e47: 90 get_ExitEvent`, `1e64: 74 Log`, `1e8a: 164 ApplyDependencyCleanup`, `1e94: 74 Log`, `1e9a: 153 get_Rooms`, `1ea6: 74 Log`, `1f2a: 74 Log`, `1f4b: 74 Log`

### 175 `CreateMandatoryStraightPaths`

`0: 643 .ctor`, `3d: 159 get_MainPathLength`, `66: 74 Log`, `71: 74 Log`, `c5: 555 <CreateMandatoryStraightPaths>b__49_4`, `f1: 74 Log`, `121: 123 get_RoomId`, `214: 153 get_Rooms`, `22c: 556 <CreateMandatoryStraightPaths>b__49_0`, `250: 557 <CreateMandatoryStraightPaths>b__49_1`, `274: 558 <CreateMandatoryStraightPaths>b__49_2`, `28b: 644 <CreateMandatoryStraightPaths>b__3`, `2d7: 74 Log`, `2ec: 646 .ctor`, `309: 648 .ctor`, `328: 74 Log`, `33c: 647 <CreateMandatoryStraightPaths>b__5`, `354: 129 get_AvailableDoors`, `37b: 74 Log`, `3a8: 153 get_Rooms`, `3b4: 649 <CreateMandatoryStraightPaths>b__6`, `3d8: 129 get_AvailableDoors`, `3ec: 131 get_UsedDoors`, `42e: 74 Log`, `435: 129 get_AvailableDoors`, `444: 123 get_RoomId`, `450: 100 get_EventNumber`, `457: 123 get_RoomId`, `45e: 100 get_EventNumber`, `463: 173 CreateTwoWayLink`, `46a: 129 get_AvailableDoors`, `479: 131 get_UsedDoors`, `4bf: 123 get_RoomId`, `4de: 100 get_EventNumber`, `517: 100 get_EventNumber`, `534: 74 Log`, `53e: 74 Log`, `590: 559 <CreateMandatoryStraightPaths>b__49_7`, `5df: 645 <CreateMandatoryStraightPaths>b__8`, `5fb: 650 <CreateMandatoryStraightPaths>b__9`, `636: 74 Log`, `667: 153 get_Rooms`, `673: 651 <CreateMandatoryStraightPaths>b__10`, `687: 131 get_UsedDoors`, `69a: 129 get_AvailableDoors`, `6ea: 123 get_RoomId`, `709: 100 get_EventNumber`, `726: 74 Log`, `74b: 656 .ctor`, `788: 123 get_RoomId`, `79c: 135 get_IsOneWayRoom`, `7b3: 123 get_RoomId`, `7c2: 74 Log`, `7ce: 129 get_AvailableDoors`, `7ef: 657 <CreateMandatoryStraightPaths>b__13`, `86a: 123 get_RoomId`, `879: 74 Log`, `893: 658 <CreateMandatoryStraightPaths>b__14`, `8d4: 659 <CreateMandatoryStraightPaths>b__15`, `91a: 123 get_RoomId`, `929: 74 Log`, `936: 123 get_RoomId`, `93d: 100 get_EventNumber`, `944: 123 get_RoomId`, `950: 100 get_EventNumber`, `955: 173 CreateTwoWayLink`, `95c: 129 get_AvailableDoors`, `96b: 131 get_UsedDoors`, `987: 129 get_AvailableDoors`, `99b: 131 get_UsedDoors`, `9c1: 129 get_AvailableDoors`, `9d0: 131 get_UsedDoors`, `a44: 123 get_RoomId`, `a5e: 100 get_EventNumber`, `a78: 123 get_RoomId`, `a97: 100 get_EventNumber`, `aa8: 74 Log`, `acf: 165 SelectEligibleDoor`, `ae1: 123 get_RoomId`, `af0: 74 Log`, `b03: 123 get_RoomId`, `b0a: 100 get_EventNumber`, `b11: 123 get_RoomId`, `b18: 100 get_EventNumber`, `b1d: 173 CreateTwoWayLink`, `b40: 129 get_AvailableDoors`, `b4f: 131 get_UsedDoors`, `b5d: 129 get_AvailableDoors`, `b6c: 131 get_UsedDoors`, `bb1: 123 get_RoomId`, `bcb: 100 get_EventNumber`, `be5: 123 get_RoomId`, `bff: 100 get_EventNumber`, `c10: 74 Log`, `c17: 129 get_AvailableDoors`, `c42: 74 Log`, `c54: 129 get_AvailableDoors`, `c63: 131 get_UsedDoors`, `c7d: 123 get_RoomId`, `c89: 100 get_EventNumber`, `c9c: 100 get_EventNumber`, `ca1: 173 CreateTwoWayLink`, `cd5: 123 get_RoomId`, `cf4: 100 get_EventNumber`, `d2d: 100 get_EventNumber`, `d3e: 74 Log`, `d8b: 74 Log`, `d97: 74 Log`, `db9: 74 Log`, `dc3: 74 Log`, `dfc: 123 get_RoomId`

### 176 `CreateSecondaryPaths`

`0: 660 .ctor`, `e: 159 get_MainPathLength`, `22: 153 get_Rooms`, `2d: 661 <CreateSecondaryPaths>b__0`, `4b: 560 <CreateSecondaryPaths>b__50_1`, `6c: 153 get_Rooms`, `77: 663 <CreateSecondaryPaths>b__2`, `88: 153 get_Rooms`, `a0: 561 <CreateSecondaryPaths>b__50_3`, `c4: 562 <CreateSecondaryPaths>b__50_4`, `db: 664 <CreateSecondaryPaths>b__5`, `103: 153 get_Rooms`, `10e: 665 <CreateSecondaryPaths>b__6`, `152: 153 get_Rooms`, `166: 153 get_Rooms`, `186: 153 get_Rooms`, `1f8: 74 Log`, `249: 74 Log`, `250: 178 BlockAllDoors`, `29e: 74 Log`, `2a5: 178 BlockAllDoors`, `2c7: 153 get_Rooms`, `2df: 563 <CreateSecondaryPaths>b__50_7`, `303: 564 <CreateSecondaryPaths>b__50_8`, `330: 565 <CreateSecondaryPaths>b__50_9`, `35b: 74 Log`, `363: 666 <CreateSecondaryPaths>b__10`, `398: 74 Log`, `3a2: 74 Log`, `3b4: 74 Log`, `3be: 74 Log`, `3ed: 74 Log`, `401: 566 <CreateSecondaryPaths>b__50_11`, `440: 155 get_MaxStraightPaths`, `48c: 74 Log`, `4be: 153 get_Rooms`, `4d3: 135 get_IsOneWayRoom`, `4df: 137 get_IsSingleDoorRoom`, `4f2: 129 get_AvailableDoors`, `50d: 100 get_EventNumber`, `551: 129 get_AvailableDoors`, `560: 131 get_UsedDoors`, `59b: 100 get_EventNumber`, `5b8: 74 Log`, `5f7: 74 Log`, `629: 153 get_Rooms`, `669: 74 Log`, `67e: 85 get_EligibleDestinationEvents`, `68c: 87 get_EligibleSourceEvents`, `69f: 129 get_AvailableDoors`, `6ba: 100 get_EventNumber`, `6fe: 129 get_AvailableDoors`, `70d: 131 get_UsedDoors`, `748: 100 get_EventNumber`, `765: 74 Log`, `7a4: 74 Log`, `7ac: 667 <CreateSecondaryPaths>b__12`, `7cf: 567 <CreateSecondaryPaths>b__50_25`, `7f1: 703 .ctor`, `812: 704 <CreateSecondaryPaths>b__26`, `83e: 568 <CreateSecondaryPaths>b__50_27`, `862: 569 <CreateSecondaryPaths>b__50_28`, `89e: 123 get_RoomId`, `8ea: 74 Log`, `90a: 153 get_Rooms`, `922: 570 <CreateSecondaryPaths>b__50_13`, `951: 707 .ctor`, `971: 708 <CreateSecondaryPaths>b__30`, `998: 709 .ctor`, `9a6: 123 get_RoomId`, `9bb: 129 get_AvailableDoors`, `9c2: 710 <CreateSecondaryPaths>b__31`, `9eb: 123 get_RoomId`, `9fa: 74 Log`, `a43: 74 Log`, `a51: 175 CreateMandatoryStraightPaths`, `a5b: 74 Log`, `a64: 153 get_Rooms`, `a73: 131 get_UsedDoors`, `a90: 153 get_Rooms`, `a9f: 131 get_UsedDoors`, `acb: 571 <CreateSecondaryPaths>b__50_14`, `b30: 123 get_RoomId`, `b69: 74 Log`, `ba3: 155 get_MaxStraightPaths`, `bf4: 74 Log`, `c05: 155 get_MaxStraightPaths`, `c1f: 74 Log`, `c4c: 74 Log`, `c59: 711 .ctor`, `ccb: 123 get_RoomId`, `cda: 74 Log`, `cec: 153 get_Rooms`, `d14: 668 <CreateSecondaryPaths>b__33`, `d4c: 669 <CreateSecondaryPaths>b__34`, `d74: 572 <CreateSecondaryPaths>b__50_35`, `da8: 671 <CreateSecondaryPaths>b__36`, `dfb: 672 <CreateSecondaryPaths>b__38`, `e31: 129 get_AvailableDoors`, `e45: 712 <CreateSecondaryPaths>b__39`, `e7d: 673 <CreateSecondaryPaths>b__40`, `eb5: 674 <CreateSecondaryPaths>b__41`, `f13: 123 get_RoomId`, `f22: 74 Log`, `f2e: 74 Log`, `f41: 74 Log`, `fa0: 123 get_RoomId`, `faa: 87 get_EligibleSourceEvents`, `fc1: 123 get_RoomId`, `fd0: 74 Log`, `ff9: 150 FindTriggerByEventNumber`, `1015: 153 get_Rooms`, `1021: 713 <CreateSecondaryPaths>b__32`, `1035: 129 get_AvailableDoors`, `104d: 129 get_AvailableDoors`, `1061: 131 get_UsedDoors`, `108c: 123 get_RoomId`, `10ab: 100 get_EventNumber`, `10c8: 74 Log`, `10e9: 123 get_RoomId`, `1108: 100 get_EventNumber`, `1125: 74 Log`, `1246: 123 get_RoomId`, `1260: 100 get_EventNumber`, `1271: 74 Log`, `12ad: 123 get_RoomId`, `12c7: 100 get_EventNumber`, `12e1: 123 get_RoomId`, `12fb: 100 get_EventNumber`, `130c: 74 Log`, `1328: 714 .ctor`, `133a: 135 get_IsOneWayRoom`, `1343: 137 get_IsSingleDoorRoom`, `1355: 129 get_AvailableDoors`, `1387: 675 <CreateSecondaryPaths>b__42`, `13af: 123 get_RoomId`, `13bb: 684 .ctor`, `13cb: 123 get_RoomId`, `13de: 685 <CreateSecondaryPaths>b__43`, `1456: 123 get_RoomId`, `1475: 129 get_AvailableDoors`, `147c: 715 <CreateSecondaryPaths>b__44`, `1493: 129 get_AvailableDoors`, `149a: 716 <CreateSecondaryPaths>b__45`, `14c2: 123 get_RoomId`, `14c9: 100 get_EventNumber`, `14d0: 123 get_RoomId`, `14dc: 100 get_EventNumber`, `14e1: 173 CreateTwoWayLink`, `1518: 123 get_RoomId`, `1532: 100 get_EventNumber`, `154c: 123 get_RoomId`, `156b: 100 get_EventNumber`, `157c: 74 Log`, `15a4: 129 get_AvailableDoors`, `15b8: 131 get_UsedDoors`, `15cb: 129 get_AvailableDoors`, `15da: 131 get_UsedDoors`, `15ed: 123 get_RoomId`, `15fc: 74 Log`, `1628: 123 get_RoomId`, `162f: 100 get_EventNumber`, `1636: 123 get_RoomId`, `163d: 100 get_EventNumber`, `1642: 173 CreateTwoWayLink`, `1649: 137 get_IsSingleDoorRoom`, `1685: 123 get_RoomId`, `169f: 100 get_EventNumber`, `16b9: 123 get_RoomId`, `16d3: 100 get_EventNumber`, `16f0: 74 Log`, `172c: 123 get_RoomId`, `1746: 100 get_EventNumber`, `1760: 123 get_RoomId`, `177a: 100 get_EventNumber`, `1797: 74 Log`, `17ba: 129 get_AvailableDoors`, `17c9: 131 get_UsedDoors`, `17d7: 129 get_AvailableDoors`, `17e6: 131 get_UsedDoors`, `17f4: 137 get_IsSingleDoorRoom`, `180c: 123 get_RoomId`, `181b: 74 Log`, `183a: 123 get_RoomId`, `1854: 123 get_RoomId`, `1871: 74 Log`, `187b: 74 Log`, `1894: 74 Log`, `189e: 74 Log`, `18ab: 153 get_Rooms`, `18c3: 573 <CreateSecondaryPaths>b__50_15`, `18da: 676 <CreateSecondaryPaths>b__16`, `18eb: 678 <CreateSecondaryPaths>b__17`, `190c: 153 get_Rooms`, `1924: 574 <CreateSecondaryPaths>b__50_18`, `193b: 679 <CreateSecondaryPaths>b__19`, `194c: 681 <CreateSecondaryPaths>b__20`, `19a3: 74 Log`, `19bf: 129 get_AvailableDoors`, `19d5: 123 get_RoomId`, `19e4: 74 Log`, `19f5: 690 .ctor`, `1a1d: 153 get_Rooms`, `1a29: 691 <CreateSecondaryPaths>b__50`, `1a3d: 129 get_AvailableDoors`, `1a53: 123 get_RoomId`, `1a5f: 100 get_EventNumber`, `1a66: 123 get_RoomId`, `1a6d: 100 get_EventNumber`, `1a72: 173 CreateTwoWayLink`, `1a79: 129 get_AvailableDoors`, `1a8d: 131 get_UsedDoors`, `1ac2: 129 get_AvailableDoors`, `1ad1: 131 get_UsedDoors`, `1b0f: 123 get_RoomId`, `1b2e: 100 get_EventNumber`, `1b48: 123 get_RoomId`, `1b62: 100 get_EventNumber`, `1b7f: 74 Log`, `1b8d: 123 get_RoomId`, `1b9c: 74 Log`, `1ba8: 74 Log`, `1bb2: 74 Log`, `1c21: 74 Log`, `1c2e: 692 .ctor`, `1c90: 123 get_RoomId`, `1ca1: 87 get_EligibleSourceEvents`, `1cbc: 123 get_RoomId`, `1ccb: 74 Log`, `1cde: 150 FindTriggerByEventNumber`, `1ce6: 153 get_Rooms`, `1cf2: 693 <CreateSecondaryPaths>b__51`, `1d07: 123 get_RoomId`, `1d13: 100 get_EventNumber`, `1d1a: 123 get_RoomId`, `1d21: 100 get_EventNumber`, `1d26: 173 CreateTwoWayLink`, `1d45: 123 get_RoomId`, `1d64: 100 get_EventNumber`, `1d7e: 123 get_RoomId`, `1d98: 100 get_EventNumber`, `1da9: 74 Log`, `1dd1: 129 get_AvailableDoors`, `1de5: 131 get_UsedDoors`, `1e07: 129 get_AvailableDoors`, `1e16: 131 get_UsedDoors`, `1e3c: 123 get_RoomId`, `1e56: 123 get_RoomId`, `1e73: 74 Log`, `1ebe: 74 Log`, `1ec8: 694 .ctor`, `1f2e: 153 get_Rooms`, `1f3a: 695 <CreateSecondaryPaths>b__52`, `1f4d: 153 get_Rooms`, `1f59: 696 <CreateSecondaryPaths>b__53`, `1f6e: 123 get_RoomId`, `1f7a: 100 get_EventNumber`, `1f81: 123 get_RoomId`, `1f8d: 100 get_EventNumber`, `1f92: 173 CreateTwoWayLink`, `1fb1: 123 get_RoomId`, `1fd0: 100 get_EventNumber`, `1fea: 123 get_RoomId`, `2009: 100 get_EventNumber`, `201a: 74 Log`, `2047: 129 get_AvailableDoors`, `205b: 131 get_UsedDoors`, `206e: 129 get_AvailableDoors`, `2082: 131 get_UsedDoors`, `20ad: 123 get_RoomId`, `20c7: 123 get_RoomId`, `20e4: 74 Log`, `2103: 697 .ctor`, `2119: 153 get_Rooms`, `2125: 698 <CreateSecondaryPaths>b__54`, `213a: 123 get_RoomId`, `2146: 100 get_EventNumber`, `214d: 123 get_RoomId`, `2159: 100 get_EventNumber`, `215e: 173 CreateTwoWayLink`, `217d: 123 get_RoomId`, `219c: 100 get_EventNumber`, `21b6: 123 get_RoomId`, `21d5: 100 get_EventNumber`, `21f2: 74 Log`, `220c: 129 get_AvailableDoors`, `2220: 131 get_UsedDoors`, `2238: 123 get_RoomId`, `2247: 74 Log`, `224d: 179 LogUnusedRooms`, `2253: 177 LogAvailableDoorsSummary`, `22f2: 153 get_Rooms`, `22fe: 131 get_UsedDoors`, `233f: 153 get_Rooms`, `234b: 131 get_UsedDoors`, `2374: 153 get_Rooms`, `2383: 131 get_UsedDoors`

### 177 `LogAvailableDoorsSummary`

`5: 74 Log`, `19: 153 get_Rooms`, `31: 575 <LogAvailableDoorsSummary>b__51_0`, `63: 137 get_IsSingleDoorRoom`, `78: 123 get_RoomId`, `8b: 87 get_EligibleSourceEvents`, `99: 87 get_EligibleSourceEvents`, `aa: 135 get_IsOneWayRoom`, `bf: 123 get_RoomId`, `d2: 87 get_EligibleSourceEvents`, `dd: 87 get_EligibleSourceEvents`, `e9: 85 get_EligibleDestinationEvents`, `f4: 85 get_EligibleDestinationEvents`, `10e: 123 get_RoomId`, `12b: 127 get_Triggers`, `13e: 576 <LogAvailableDoorsSummary>b__51_12`, `169: 131 get_UsedDoors`, `184: 100 get_EventNumber`, `194: 100 get_EventNumber`, `1a4: 100 get_EventNumber`, `1d7: 129 get_AvailableDoors`, `1f2: 100 get_EventNumber`, `202: 100 get_EventNumber`, `212: 100 get_EventNumber`, `24a: 577 <LogAvailableDoorsSummary>b__51_1`, `26e: 578 <LogAvailableDoorsSummary>b__51_2`, `2a0: 579 <LogAvailableDoorsSummary>b__51_3`, `2c4: 580 <LogAvailableDoorsSummary>b__51_4`, `2e8: 133 get_BlockedDoors`, `2fb: 581 <LogAvailableDoorsSummary>b__51_5`, `31f: 582 <LogAvailableDoorsSummary>b__51_6`, `343: 583 <LogAvailableDoorsSummary>b__51_7`, `375: 584 <LogAvailableDoorsSummary>b__51_8`, `399: 585 <LogAvailableDoorsSummary>b__51_9`, `3cb: 586 <LogAvailableDoorsSummary>b__51_10`, `3ef: 587 <LogAvailableDoorsSummary>b__51_11`, `429: 123 get_RoomId`, `522: 74 Log`, `565: 74 Log`, `580: 74 Log`, `5a7: 74 Log`, `5b3: 74 Log`, `5bd: 74 Log`, `600: 74 Log`, `616: 74 Log`, `639: 74 Log`

### 178 `BlockAllDoors`

`1: 129 get_AvailableDoors`, `1c: 129 get_AvailableDoors`, `29: 133 get_BlockedDoors`, `66: 133 get_BlockedDoors`, `84: 123 get_RoomId`, `a1: 74 Log`

### 179 `LogUnusedRooms`

`5: 74 Log`, `b: 153 get_Rooms`, `23: 588 <LogUnusedRooms>b__53_0`, `80: 74 Log`, `94: 589 <LogUnusedRooms>b__53_1`, `bd: 135 get_IsOneWayRoom`, `c7: 717 .ctor`, `dc: 123 get_RoomId`, `108: 87 get_EligibleSourceEvents`, `110: 129 get_AvailableDoors`, `117: 718 <LogUnusedRooms>b__2`, `133: 85 get_EligibleDestinationEvents`, `13b: 129 get_AvailableDoors`, `142: 719 <LogUnusedRooms>b__3`, `155: 133 get_BlockedDoors`, `16e: 133 get_BlockedDoors`, `1e4: 129 get_AvailableDoors`, `20b: 133 get_BlockedDoors`, `224: 133 get_BlockedDoors`, `256: 129 get_AvailableDoors`, `291: 123 get_RoomId`, `2c3: 74 Log`, `2e4: 74 Log`, `2ee: 74 Log`

### 180 `WriteUsedRoomList`

`1a: 74 Log`, `21: 153 get_Rooms`, `2c: 188 <WriteUsedRoomList>b__54_0`, `4a: 590 <WriteUsedRoomList>b__54_1`, `c1: 74 Log`, `eb: 74 Log`

### 181 `DetectAmbiguousReturnFiles`

`13: 74 Log`, `fb: 591 <DetectAmbiguousReturnFiles>b__55_1`, `167: 592 <DetectAmbiguousReturnFiles>b__55_0`, `193: 74 Log`, `19d: 74 Log`, `1a7: 74 Log`, `1c7: 74 Log`, `1e2: 74 Log`, `1ec: 74 Log`, `21b: 74 Log`, `23e: 74 Log`, `264: 74 Log`, `26e: 74 Log`, `278: 74 Log`, `283: 74 Log`

### 182 `ExportPathSegments`

`ac: 74 Log`, `e3: 74 Log`, `f4: 183 FindPathToTarget`, `103: 184 ExportPath`, `126: 74 Log`, `130: 74 Log`

### 183 `FindPathToTarget`

`9b: 74 Log`, `b9: 74 Log`, `d8: 74 Log`, `e0: 153 get_Rooms`, `f5: 129 get_AvailableDoors`, `fc: 131 get_UsedDoors`, `109: 131 get_UsedDoors`, `16b: 74 Log`, `1ab: 127 get_Triggers`, `1cd: 74 Log`, `1e7: 593 <FindPathToTarget>b__57_0`, `259: 74 Log`, `2b5: 100 get_EventNumber`, `2f9: 74 Log`, `301: 185 GetNextRoomIdFromTrigger`, `32c: 100 get_EventNumber`, `35e: 74 Log`, `372: 153 get_Rooms`, `39a: 100 get_EventNumber`, `3b7: 74 Log`, `3e5: 100 get_EventNumber`, `417: 74 Log`, `468: 100 get_EventNumber`, `485: 74 Log`, `4f7: 74 Log`

### 184 `ExportPath`

`39: 74 Log`, `4e: 74 Log`, `c4: 74 Log`, `ce: 74 Log`

### 185 `GetNextRoomIdFromTrigger`

`1b: 74 Log`, `28: 114 get_DestinationStage`, `33: 116 get_DestinationRoom`, `3d: 74 Log`, `43: 116 get_DestinationRoom`, `4a: 114 get_DestinationStage`, `69: 100 get_EventNumber`, `a2: 74 Log`, `a8: 153 get_Rooms`, `c0: 74 Log`, `f7: 74 Log`, `14f: 74 Log`, `1a4: 153 get_Rooms`, `1f9: 74 Log`, `248: 74 Log`

### 186 `SaveChanges`

`7: 153 get_Rooms`, `23: 121 get_FileName`, `35: 151 WriteToFile`, `45: 74 Log`

### 188 `<WriteUsedRoomList>b__54_0`

`1: 127 get_Triggers`, `7: 189 <WriteUsedRoomList>b__54_2`

### 209 `ParseHexList`

`25: 722 <ParseHexList>b__3_0`, `49: 723 <ParseHexList>b__3_1`, `6d: 724 <ParseHexList>b__3_2`

### 210 `LoadConfig`

`3f: 196 Log`, `4e: 208 .ctor`, `5a: 196 Log`, `f2: 196 Log`, `109: 209 ParseHexList`, `155: 725 <LoadConfig>b__4_0`, `1ba: 209 ParseHexList`, `2e7: 196 Log`, `306: 196 Log`, `317: 208 .ctor`

### 213 `LoadExclusionsFromFile`

`51: 196 Log`, `68: 196 Log`, `13e: 728 <LoadExclusionsFromFile>b__10_0`, `162: 729 <LoadExclusionsFromFile>b__10_1`, `2e6: 196 Log`, `37f: 196 Log`, `3d6: 196 Log`, `3f5: 196 Log`

### 215 `IsRoomWhitelisted`

`2: 198 get_StageId`, `f: 199 get_RoomId`

### 216 `FindOffsetsInternal`

`1c: 730 <FindOffsetsInternal>b__13_0`, `a0: 200 .ctor`, `a5: 215 IsRoomWhitelisted`, `ae: 214 ShouldExcludeEnemy`, `c3: 214 ShouldExcludeEnemy`, `15a: 196 Log`

### 217 `ProcessEslDirectory`

`4c: 196 Log`, `5c: 735 .ctor`, `86: 216 FindOffsetsInternal`, `94: 216 FindOffsetsInternal`, `bb: 212 GetRecordData`, `d0: 211 GetRoomKey`, `11a: 736 <ProcessEslDirectory>b__0`, `138: 731 <ProcessEslDirectory>b__14_1`, `15c: 732 <ProcessEslDirectory>b__14_2`, `1c0: 733 <ProcessEslDirectory>b__14_3`, `230: 200 .ctor`, `245: 734 <ProcessEslDirectory>b__14_4`, `262: 198 get_StageId`, `279: 199 get_RoomId`, `2de: 218 WriteOffsetsToFile`, `313: 196 Log`

### 218 `WriteOffsetsToFile`

`b6: 196 Log`, `d0: 196 Log`

### 222 `.cctor`

`7f: 739 <.cctor>b__14_0`

### 223 `ModifyItaFile`

`13: 196 Log`, `20c: 196 Log`, `24d: 740 <ModifyItaFile>b__15_0`, `281: 202 get_ItemSelectionMode`, `28b: 201 get_RandomItemIds`, `29f: 201 get_RandomItemIds`, `2b2: 201 get_RandomItemIds`, `2c4: 201 get_RandomItemIds`, `2c9: 220 get_DefaultItemNumber`, `2d7: 202 get_ItemSelectionMode`, `2e6: 203 get_RandomAmountRange`, `2f2: 203 get_RandomAmountRange`, `30d: 205 get_AuraSetting`, `317: 204 get_AuraTypes`, `32b: 204 get_AuraTypes`, `33e: 204 get_AuraTypes`, `350: 204 get_AuraTypes`, `355: 221 get_DefaultAuraType`, `5f9: 196 Log`

### 224 `Start`

`0: 210 LoadConfig`, `b: 213 LoadExclusionsFromFile`, `3c: 196 Log`, `80: 206 get_FolderNameMode`, `9b: 207 get_BatchMode`, `b4: 196 Log`, `106: 207 get_BatchMode`, `112: 196 Log`, `138: 196 Log`, `140: 207 get_BatchMode`, `155: 196 Log`, `16f: 200 .ctor`, `19d: 217 ProcessEslDirectory`, `1b4: 196 Log`, `29b: 196 Log`, `2a7: 196 Log`, `2b1: 196 Log`, `36d: 196 Log`, `398: 196 Log`, `3b3: 196 Log`, `482: 196 Log`, `489: 206 get_FolderNameMode`, `4d3: 223 ModifyItaFile`, `51a: 743 <Start>b__8_0`, `58d: 196 Log`, `5ae: 196 Log`, `690: 196 Log`, `697: 206 get_FolderNameMode`, `6e1: 223 ModifyItaFile`, `728: 744 <Start>b__8_1`, `79b: 196 Log`, `7bc: 196 Log`, `7d9: 196 Log`

### 227 `ProcessAndCopyItaFiles`

`191: 268 GetFullItaPath`, `1fe: 267 GetItaFileName`

### 229 `ParseRoomFile`

`14: 747 <ParseRoomFile>b__0_0`, `38: 748 <ParseRoomFile>b__0_1`, `5c: 749 <ParseRoomFile>b__0_2`

### 230 `LoadRoomEntries`

`1: 229 ParseRoomFile`, `29: 779 .ctor`

### 236 `ExtractStringsForLocalization`

`f: 237 GetAllControls`

### 237 `GetAllControls`

`2: 854 .ctor`

### 238 `ApplyLocalization`

`2: 237 GetAllControls`, `6a: 751 GetString`, `a4: 751 GetString`

### 240 `CycleBackgroundColor`

`0: 239 AvailableColorList`, `25: 242 ApplyNewColor`

### 241 `SetNewColor`

`0: 239 AvailableColorList`, `16: 242 ApplyNewColor`

### 242 `ApplyNewColor`

`a: 231 SendMessage`, `139: 231 SendMessage`

### 243 `SetIniValue`

`0: 833 .ctor`, `32: 834 <SetIniValue>b__0`

### 245 `CopyFolder`

`e: 246 CopyAll`

### 246 `CopyAll`

`61: 246 CopyAll`

### 247 `RestoreFiles`

`1: 251 CopyEslFiles`, `1d: 192 GetMessage`, `2f: 248 PrepareFilesA`, `35: 249 PrepareFilesB`, `3e: 250 PrepareFilesC`, `83: 192 GetMessage`

### 251 `CopyEslFiles`

`126: 245 CopyFolder`

### 253 `InitializeAllRooms`

`c4: 780 .ctor`, `2f0: 780 .ctor`, `401: 780 .ctor`, `4de: 780 .ctor`, `626: 779 .ctor`, `6d9: 780 .ctor`, `7d4: 779 .ctor`, `895: 780 .ctor`, `909: 780 .ctor`, `98f: 780 .ctor`, `9c4: 780 .ctor`, `a74: 780 .ctor`, `ae5: 780 .ctor`, `b2f: 780 .ctor`, `bb8: 780 .ctor`, `c02: 780 .ctor`, `cb7: 779 .ctor`, `d8d: 780 .ctor`, `e00: 780 .ctor`, `ede: 780 .ctor`, `f4e: 780 .ctor`, `fd7: 780 .ctor`, `1078: 780 .ctor`, `1153: 780 .ctor`, `11de: 779 .ctor`, `128f: 779 .ctor`, `138f: 780 .ctor`, `14ab: 779 .ctor`, `156f: 780 .ctor`, `164a: 780 .ctor`, `16d3: 780 .ctor`, `17ae: 779 .ctor`, `184c: 780 .ctor`, `1962: 780 .ctor`, `1a62: 780 .ctor`, `1b7c: 780 .ctor`, `1c9b: 779 .ctor`, `1dcd: 780 .ctor`, `1ed3: 779 .ctor`, `1f71: 780 .ctor`, `209c: 780 .ctor`, `2137: 780 .ctor`, `21ae: 780 .ctor`, `224c: 779 .ctor`, `22c7: 779 .ctor`, `2338: 780 .ctor`, `23ab: 779 .ctor`, `241f: 780 .ctor`, `24e7: 780 .ctor`, `25ae: 779 .ctor`, `26c5: 779 .ctor`, `2752: 779 .ctor`, `293d: 780 .ctor`, `29c3: 780 .ctor`, `2a60: 780 .ctor`, `2aad: 780 .ctor`, `2b88: 780 .ctor`, `2c33: 780 .ctor`, `2cbe: 780 .ctor`, `2d6a: 780 .ctor`, `2e34: 779 .ctor`, `2ef2: 780 .ctor`, `3007: 780 .ctor`, `30cc: 780 .ctor`, `31ab: 779 .ctor`, `326e: 779 .ctor`, `32d0: 780 .ctor`, `344f: 780 .ctor`, `35b4: 780 .ctor`, `36be: 780 .ctor`, `3794: 780 .ctor`, `3859: 780 .ctor`, `38f4: 780 .ctor`, `397a: 780 .ctor`, `39eb: 780 .ctor`, `3a71: 780 .ctor`, `3b0c: 780 .ctor`, `3ba6: 780 .ctor`, `3c19: 779 .ctor`, `3c9f: 780 .ctor`, `3cd4: 780 .ctor`, `3d30: 780 .ctor`, `3e36: 779 .ctor`, `3ea7: 780 .ctor`, `3f68: 780 .ctor`, `403e: 780 .ctor`, `40c4: 780 .ctor`, `4149: 780 .ctor`, `41e4: 780 .ctor`, `4243: 780 .ctor`, `42de: 780 .ctor`, `4313: 780 .ctor`, `435a: 780 .ctor`, `43b6: 780 .ctor`, `44f5: 780 .ctor`, `4617: 780 .ctor`, `4717: 780 .ctor`, `48de: 779 .ctor`, `48ef: 780 .ctor`, `4939: 780 .ctor`, `496e: 780 .ctor`, `4a09: 780 .ctor`, `4b61: 780 .ctor`, `4c22: 780 .ctor`, `4c69: 780 .ctor`, `4cc5: 780 .ctor`, `4d4b: 780 .ctor`, `4da7: 780 .ctor`, `4db8: 780 .ctor`, `4dc9: 780 .ctor`, `4dfe: 780 .ctor`, `4e0f: 780 .ctor`

### 254 `MergeOriginalEnemyEntries`

`44: 839 .ctor`, `6f: 840 <MergeOriginalEnemyEntries>b__0`

### 258 `RandomizeNonKeyItems`

`2e4: 771 IsMagnum`, `2f5: 283 UpdateAmmoDrops`, `31d: 283 UpdateAmmoDrops`, `369: 283 UpdateAmmoDrops`, `3a9: 812 <RandomizeNonKeyItems>b__37_0`, `3e3: 753 GetDescription`, `41c: 841 .ctor`, `431: 845 .ctor`, `4ee: 842 <RandomizeNonKeyItems>b__1`, `527: 255 SelectRegularItem`, `541: 255 SelectRegularItem`, `55f: 846 <RandomizeNonKeyItems>b__3`, `589: 283 UpdateAmmoDrops`, `5ff: 256 CalculateItemAmount`, `614: 257 CalculateAuraType`, `630: 266 SafelyPlaceItem`, `675: 843 <RandomizeNonKeyItems>b__2`, `70a: 844 <RandomizeNonKeyItems>b__4`

### 259 `GetRoomsByNames`

`0: 847 .ctor`, `6: 755 get_IsEnabled`, `d: 757 get_AllRooms`, `2c: 813 <GetRoomsByNames>b__38_2`, `7d: 848 <GetRoomsByNames>b__0`, `93: 849 <GetRoomsByNames>b__1`

### 260 `RunKeyItemRandomization`

`32: 194 ClearLog`, `3c: 195 LogLine`, `46: 195 LogLine`, `50: 195 LogLine`, `5a: 195 LogLine`, `5f: 759 get_MainPathRooms`, `6a: 759 get_MainPathRooms`, `70: 757 get_AllRooms`, `ee: 269 ConditionallyPlaceKeyItems`, `10d: 271 LoadRoomListFromFile`, `119: 272 FindRoomsAfterDivergence`, `15f: 269 ConditionallyPlaceKeyItems`, `198: 269 ConditionallyPlaceKeyItems`, `1a4: 271 LoadRoomListFromFile`, `1b0: 272 FindRoomsAfterDivergence`, `1f6: 269 ConditionallyPlaceKeyItems`, `232: 269 ConditionallyPlaceKeyItems`, `2d7: 269 ConditionallyPlaceKeyItems`, `38c: 269 ConditionallyPlaceKeyItems`, `3d2: 269 ConditionallyPlaceKeyItems`, `408: 269 ConditionallyPlaceKeyItems`, `43e: 269 ConditionallyPlaceKeyItems`, `4ce: 269 ConditionallyPlaceKeyItems`, `559: 269 ConditionallyPlaceKeyItems`, `60e: 269 ConditionallyPlaceKeyItems`, `696: 757 get_AllRooms`, `69d: 282 GetPathRestrictedTargetRooms`, `6ac: 269 ConditionallyPlaceKeyItems`, `6b9: 757 get_AllRooms`, `6c0: 282 GetPathRestrictedTargetRooms`, `6cf: 269 ConditionallyPlaceKeyItems`, `720: 269 ConditionallyPlaceKeyItems`, `76c: 269 ConditionallyPlaceKeyItems`, `7cb: 757 get_AllRooms`, `7d2: 282 GetPathRestrictedTargetRooms`, `7e1: 269 ConditionallyPlaceKeyItems`, `81a: 269 ConditionallyPlaceKeyItems`, `88e: 757 get_AllRooms`, `895: 282 GetPathRestrictedTargetRooms`, `8a4: 269 ConditionallyPlaceKeyItems`, `8dd: 269 ConditionallyPlaceKeyItems`, `955: 271 LoadRoomListFromFile`, `961: 271 LoadRoomListFromFile`, `96d: 272 FindRoomsAfterDivergence`, `988: 269 ConditionallyPlaceKeyItems`, `9c1: 269 ConditionallyPlaceKeyItems`, `9cd: 271 LoadRoomListFromFile`, `9dc: 269 ConditionallyPlaceKeyItems`, `a6e: 269 ConditionallyPlaceKeyItems`, `ae4: 269 ConditionallyPlaceKeyItems`, `b55: 271 LoadRoomListFromFile`, `b61: 272 FindRoomsAfterDivergence`, `b7d: 269 ConditionallyPlaceKeyItems`, `b8f: 269 ConditionallyPlaceKeyItems`, `cdd: 269 ConditionallyPlaceKeyItems`, `d39: 271 LoadRoomListFromFile`, `d45: 272 FindRoomsAfterDivergence`, `d61: 269 ConditionallyPlaceKeyItems`, `d73: 269 ConditionallyPlaceKeyItems`, `deb: 269 ConditionallyPlaceKeyItems`, `e0b: 757 get_AllRooms`, `e12: 282 GetPathRestrictedTargetRooms`, `e60: 269 ConditionallyPlaceKeyItems`, `ec1: 269 ConditionallyPlaceKeyItems`, `f22: 269 ConditionallyPlaceKeyItems`, `fb2: 269 ConditionallyPlaceKeyItems`, `1028: 269 ConditionallyPlaceKeyItems`, `10b3: 269 ConditionallyPlaceKeyItems`, `10bf: 271 LoadRoomListFromFile`, `1106: 272 FindRoomsAfterDivergence`, `1122: 269 ConditionallyPlaceKeyItems`, `1131: 269 ConditionallyPlaceKeyItems`, `116a: 269 ConditionallyPlaceKeyItems`, `11af: 272 FindRoomsAfterDivergence`, `11cb: 269 ConditionallyPlaceKeyItems`, `11da: 269 ConditionallyPlaceKeyItems`, `1213: 269 ConditionallyPlaceKeyItems`, `1256: 269 ConditionallyPlaceKeyItems`, `1310: 269 ConditionallyPlaceKeyItems`, `138a: 269 ConditionallyPlaceKeyItems`, `13f5: 269 ConditionallyPlaceKeyItems`, `1411: 271 LoadRoomListFromFile`, `1487: 269 ConditionallyPlaceKeyItems`, `15ce: 269 ConditionallyPlaceKeyItems`, `1603: 269 ConditionallyPlaceKeyItems`, `1662: 263 ManuallyPlaceJewel`, `1673: 263 ManuallyPlaceJewel`, `1684: 263 ManuallyPlaceJewel`, `1695: 263 ManuallyPlaceJewel`, `16a6: 263 ManuallyPlaceJewel`, `16b7: 263 ManuallyPlaceJewel`, `16cb: 263 ManuallyPlaceJewel`, `16df: 263 ManuallyPlaceJewel`, `170a: 263 ManuallyPlaceJewel`, `1733: 195 LogLine`

### 261 `AddUnconditionalNonKeyEntries`

`212: 755 get_IsEnabled`

### 262 `MainItemRandomizer`

`11e: 245 CopyFolder`, `12d: 245 CopyFolder`, `141: 224 Start`, `1ca: 756 set_IsEnabled`, `1cf: 755 get_IsEnabled`, `1e4: 271 LoadRoomListFromFile`, `220: 758 set_AllRooms`, `225: 757 get_AllRooms`, `23c: 271 LoadRoomListFromFile`, `241: 760 set_MainPathRooms`, `246: 757 get_AllRooms`, `24d: 253 InitializeAllRooms`, `256: 276 GenerateDefinitiveItaDumps`, `26a: 814 <MainItemRandomizer>b__41_0`, `289: 815 <MainItemRandomizer>b__41_1`, `31e: 277 LoadRoomItaTextDump`, `341: 757 get_AllRooms`, `348: 278 MergePreKeyRandoEntries`, `36d: 260 RunKeyItemRandomization`, `374: 261 AddUnconditionalNonKeyEntries`, `389: 195 LogLine`, `3c4: 757 get_AllRooms`, `3cf: 269 ConditionallyPlaceKeyItems`, `3f0: 816 <MainItemRandomizer>b__41_2`, `414: 269 ConditionallyPlaceKeyItems`, `41e: 279 MergePostKeyRandoEntries`, `426: 254 MergeOriginalEnemyEntries`, `430: 258 RandomizeNonKeyItems`, `460: 267 GetItaFileName`, `4e5: 227 ProcessAndCopyItaFiles`

### 268 `GetFullItaPath`

`1: 267 GetItaFileName`

### 269 `ConditionallyPlaceKeyItems`

`10: 817 <ConditionallyPlaceKeyItems>b__49_0`, `27: 755 get_IsEnabled`, `43: 818 <ConditionallyPlaceKeyItems>b__49_1`, `f0: 755 get_IsEnabled`, `16c: 259 GetRoomsByNames`, `191: 761 get_ExcludedKeyItems`, `1d1: 819 <ConditionallyPlaceKeyItems>b__49_2`, `212: 755 get_IsEnabled`, `298: 270 RandomizeKeyItems`

### 270 `RandomizeKeyItems`

`10: 820 <RandomizeKeyItems>b__50_0`, `267: 266 SafelyPlaceItem`, `278: 753 GetDescription`, `380: 195 LogLine`

### 271 `LoadRoomListFromFile`

`31: 821 <LoadRoomListFromFile>b__51_0`, `55: 822 <LoadRoomListFromFile>b__51_1`

### 273 `GetItemCountFromDump`

`f: 823 <GetItemCountFromDump>b__53_0`

### 275 `ExtractItemNumberPositions`

`10: 274 GetEnemyOffsetFromHeader`

### 276 `GenerateDefinitiveItaDumps`

`4e: 267 GetItaFileName`, `ec: 273 GetItemCountFromDump`, `f6: 273 GetItemCountFromDump`, `106: 850 .ctor`, `127: 274 GetEnemyOffsetFromHeader`, `17b: 851 <GenerateDefinitiveItaDumps>b__2`, `291: 274 GetEnemyOffsetFromHeader`, `3f9: 275 ExtractItemNumberPositions`, `427: 824 <GenerateDefinitiveItaDumps>b__56_0`, `482: 275 ExtractItemNumberPositions`, `4b0: 825 <GenerateDefinitiveItaDumps>b__56_1`

### 277 `LoadRoomItaTextDump`

`6: 267 GetItaFileName`, `11: 267 GetItaFileName`

### 278 `MergePreKeyRandoEntries`

`67: 775 ParseRoomFile`, `85: 776 get_SecondaryOffsetsUsed`

### 279 `MergePostKeyRandoEntries`

`55: 775 ParseRoomFile`, `7d: 852 .ctor`, `8c: 776 get_SecondaryOffsetsUsed`, `d3: 853 <MergePostKeyRandoEntries>b__0`

### 280 `LoadEnemyDropWhitelistFromFile`

`7e: 826 <LoadEnemyDropWhitelistFromFile>b__60_0`

### 288 `IsZealotOrGarradorEnabled`

`1: 286 IsZealotEnabled`, `9: 287 IsGarradorEnabled`

### 315 `GetSelectedGanados`

`7: 284 IsRegularVillagerEnabled`, `27: 285 IsDrSalvadorEnabled`, `3a: 288 IsZealotOrGarradorEnabled`, `4d: 289 IsRegularIslandGanadoEnabled`, `55: 290 IsArmoredGanadoEnabled`, `8b: 290 IsArmoredGanadoEnabled`, `9e: 291 IsJJEnabled`, `a6: 292 IsSuperSalvadorEnabled`, `ae: 781 get_ChosenJJOrSuperSalvador`, `bc: 781 get_ChosenJJOrSuperSalvador`

### 316 `GetSelectedGanados`

`7: 284 IsRegularVillagerEnabled`, `1a: 285 IsDrSalvadorEnabled`, `2d: 288 IsZealotOrGarradorEnabled`, `40: 289 IsRegularIslandGanadoEnabled`, `53: 290 IsArmoredGanadoEnabled`, `66: 291 IsJJEnabled`, `79: 292 IsSuperSalvadorEnabled`

### 317 `GetNextGanadoVariation`

`5e6: 285 IsDrSalvadorEnabled`, `5ee: 284 IsRegularVillagerEnabled`, `6a2: 287 IsGarradorEnabled`, `6aa: 286 IsZealotEnabled`, `92b: 291 IsJJEnabled`, `933: 289 IsRegularIslandGanadoEnabled`, `a4c: 290 IsArmoredGanadoEnabled`, `b71: 292 IsSuperSalvadorEnabled`, `b79: 289 IsRegularIslandGanadoEnabled`

### 318 `GetNextEnemyBytes`

`1d0: 317 GetNextGanadoVariation`

### 321 `GetSelectedNonGanados`

`7: 293 IsArmaduraEnabled`, `1a: 294 IsWolfEnabled`, `2d: 295 IsRegeneratorEnabled`, `40: 296 IsIronMaidenEnabled`, `53: 297 IsGiganteEnabled`, `66: 298 IsVerdugoEnabled`, `79: 300 IsHumanSaddlerEnabled`, `8c: 306 IsKrauserMutatedEnabled`, `9f: 299 IsFlyingNovistadorEnabled`, `b2: 301 IsCowEnabled`, `c5: 303 IsChickenEnabled`, `d8: 304 IsGroundRobotEnabled`, `eb: 305 IsParasiteEnabled`, `fe: 308 IsBassEnabled`, `111: 309 IsBearTrapEnabled`, `124: 310 IsWireTrapEnabled`, `137: 311 IsDroneEnabled`, `14a: 312 IsMendezEnabled`, `15d: 307 IsKnifeKrauserEnabled`, `170: 313 IsNPCSalazarEnabled`, `183: 314 IsU3Enabled`

### 323 `GetAllSelectedEnemies`

`8: 315 GetSelectedGanados`, `11: 321 GetSelectedNonGanados`, `20: 322 GetSelectedNonGanadosB`

### 324 `GetAllSelectedNonGanados`

`8: 321 GetSelectedNonGanados`, `14: 322 GetSelectedNonGanadosB`

### 325 `GetSelectedBosses`

`0: 829 .ctor`, `c1: 830 <GetSelectedBosses>b__0`, `f2: 334 GetSafeSelectedGanado`

### 327 `SetMerchants`

`20: 326 WriteMerchant`, `4b: 326 WriteMerchant`, `5a: 326 WriteMerchant`, `69: 326 WriteMerchant`, `186: 326 WriteMerchant`, `195: 326 WriteMerchant`, `27c: 329 WriteNewEnemyEntry`, `28b: 326 WriteMerchant`

### 328 `MoveAndRemoveEnemies`

`40: 330 WriteNewEnemyEntry`, `6f: 330 WriteNewEnemyEntry`, `9a: 330 WriteNewEnemyEntry`, `713: 330 WriteNewEnemyEntry`, `743: 330 WriteNewEnemyEntry`, `773: 330 WriteNewEnemyEntry`

### 332 `GetSafeSelectedEnemy`

`1: 316 GetSelectedGanados`, `12: 334 GetSafeSelectedGanado`, `1a: 321 GetSelectedNonGanados`, `34: 827 <GetSafeSelectedEnemy>b__117_0`

### 334 `GetSafeSelectedGanado`

`2: 315 GetSelectedGanados`, `f: 321 GetSelectedNonGanados`, `5d: 333 IsEnemyGanado`

### 335 `EnemyFilterB`

`55e: 334 GetSafeSelectedGanado`, `5b1: 316 GetSelectedGanados`, `5df: 334 GetSafeSelectedGanado`, `683: 316 GetSelectedGanados`, `6aa: 334 GetSafeSelectedGanado`, `70d: 316 GetSelectedGanados`, `734: 334 GetSafeSelectedGanado`, `7ae: 334 GetSafeSelectedGanado`, `859: 334 GetSafeSelectedGanado`, `8a3: 336 GetSafeBosses`, `8eb: 336 GetSafeBosses`, `9cd: 324 GetAllSelectedNonGanados`

### 337 `BossFilter`

`17c: 315 GetSelectedGanados`, `20d: 315 GetSelectedGanados`, `26d: 336 GetSafeBosses`, `2da: 336 GetSafeBosses`, `397: 334 GetSafeSelectedGanado`

### 338 `WriteEntriesForExtraEnemies`

`4a: 329 WriteNewEnemyEntry`, `77: 329 WriteNewEnemyEntry`, `bb: 329 WriteNewEnemyEntry`, `13b: 329 WriteNewEnemyEntry`, `16e: 329 WriteNewEnemyEntry`, `199: 329 WriteNewEnemyEntry`, `1c4: 329 WriteNewEnemyEntry`, `1ef: 329 WriteNewEnemyEntry`, `21e: 329 WriteNewEnemyEntry`, `24d: 329 WriteNewEnemyEntry`, `2a7: 329 WriteNewEnemyEntry`, `328: 329 WriteNewEnemyEntry`, `38d: 329 WriteNewEnemyEntry`, `401: 331 WriteNewEnemyEntry`, `42e: 331 WriteNewEnemyEntry`, `45b: 331 WriteNewEnemyEntry`, `488: 331 WriteNewEnemyEntry`, `4b5: 331 WriteNewEnemyEntry`, `4e2: 331 WriteNewEnemyEntry`, `50f: 331 WriteNewEnemyEntry`, `539: 331 WriteNewEnemyEntry`, `566: 331 WriteNewEnemyEntry`, `593: 331 WriteNewEnemyEntry`

### 339 `RandomizeBosses`

`30: 323 GetAllSelectedEnemies`, `42: 337 BossFilter`, `76: 318 GetNextEnemyBytes`, `a2: 323 GetAllSelectedEnemies`, `b4: 337 BossFilter`, `e8: 318 GetNextEnemyBytes`, `114: 323 GetAllSelectedEnemies`, `126: 337 BossFilter`, `160: 318 GetNextEnemyBytes`, `1c6: 318 GetNextEnemyBytes`, `232: 323 GetAllSelectedEnemies`, `247: 337 BossFilter`, `26a: 318 GetNextEnemyBytes`, `2c6: 315 GetSelectedGanados`, `2d1: 306 IsKrauserMutatedEnabled`, `2e5: 307 IsKnifeKrauserEnabled`, `32b: 318 GetNextEnemyBytes`

### 340 `LogExclusionChoices`

`36: 783 get_ChosenCrowCowChickenGroup`, `48: 783 get_ChosenCrowCowChickenGroup`, `5b: 828 <LogExclusionChoices>b__125_0`

### 344 `RandomizeEnemies`

`3c: 341 SetMaxEnemyAmount`, `42: 342 SetEnemyChances`, `60: 320 GetRestrictedRooms`, `66: 797 .ctor`, `6e: 291 IsJJEnabled`, `76: 292 IsSuperSalvadorEnabled`, `85: 291 IsJJEnabled`, `99: 292 IsSuperSalvadorEnabled`, `d0: 782 set_ChosenJJOrSuperSalvador`, `dd: 302 IsCrowEnabled`, `f1: 301 IsCowEnabled`, `105: 303 IsChickenEnabled`, `148: 784 set_ChosenCrowCowChickenGroup`, `155: 309 IsBearTrapEnabled`, `169: 310 IsWireTrapEnabled`, `1ad: 786 set_ChosenTrap`, `1ba: 307 IsKnifeKrauserEnabled`, `1ce: 306 IsKrauserMutatedEnabled`, `212: 788 set_ChosenKrauser`, `21f: 295 IsRegeneratorEnabled`, `233: 296 IsIronMaidenEnabled`, `277: 790 set_ChosenRegenOrMaiden`, `284: 298 IsVerdugoEnabled`, `298: 312 IsMendezEnabled`, `2dc: 794 set_ChosenVerdugoOrMendez`, `2f6: 793 get_ChosenVerdugoOrMendez`, `30e: 789 get_ChosenRegenOrMaiden`, `343: 792 set_ChosenBoss`, `354: 792 set_ChosenBoss`, `361: 305 IsParasiteEnabled`, `375: 308 IsBassEnabled`, `3b9: 796 set_ChosenParasiteOrBass`, `3c3: 340 LogExclusionChoices`, `98b: 323 GetAllSelectedEnemies`, `a1c: 325 GetSelectedBosses`, `a82: 318 GetNextEnemyBytes`, `ace: 327 SetMerchants`, `ad4: 328 MoveAndRemoveEnemies`, `adb: 338 WriteEntriesForExtraEnemies`, `ae3: 315 GetSelectedGanados`, `b21: 315 GetSelectedGanados`, `b2a: 321 GetSelectedNonGanados`, `e53: 284 IsRegularVillagerEnabled`, `e5b: 285 IsDrSalvadorEnabled`, `e6f: 286 IsZealotEnabled`, `e77: 287 IsGarradorEnabled`, `e8b: 291 IsJJEnabled`, `ea2: 292 IsSuperSalvadorEnabled`, `ec9: 289 IsRegularIslandGanadoEnabled`, `ee8: 321 GetSelectedNonGanados`, `f89: 284 IsRegularVillagerEnabled`, `f91: 285 IsDrSalvadorEnabled`, `fa5: 286 IsZealotEnabled`, `fad: 287 IsGarradorEnabled`, `fc1: 289 IsRegularIslandGanadoEnabled`, `fc9: 290 IsArmoredGanadoEnabled`, `11a5: 316 GetSelectedGanados`, `11df: 321 GetSelectedNonGanados`, `1203: 343 IsEnemyAllowedForCurrentRoomShuffle`, `14f7: 337 BossFilter`, `156a: 335 EnemyFilterB`, `1575: 319 GetNonSafeEnemies`, `1583: 831 .ctor`, `15ac: 832 <RandomizeEnemies>b__0`, `16ae: 325 GetSelectedBosses`, `174c: 318 GetNextEnemyBytes`, `22c9: 318 GetNextEnemyBytes`, `282a: 339 RandomizeBosses`

### 346 `RandomizeEnemyHealth`

`a9c: 345 ProgressiveHealthCheck`, `ae0: 345 ProgressiveHealthCheck`, `b27: 345 ProgressiveHealthCheck`

### 350 `RandomizeMerchant`

`441: 349 SetInitialUpgrade`, `478: 349 SetInitialUpgrade`, `506: 348 GetNextGrenadeOrHealingItem`, `5aa: 349 SetInitialUpgrade`, `5ea: 349 SetInitialUpgrade`, `5fa: 348 GetNextGrenadeOrHealingItem`, `60c: 348 GetNextGrenadeOrHealingItem`, `654: 349 SetInitialUpgrade`, `694: 349 SetInitialUpgrade`, `6a4: 348 GetNextGrenadeOrHealingItem`, `6b3: 348 GetNextGrenadeOrHealingItem`, `713: 348 GetNextGrenadeOrHealingItem`, `722: 348 GetNextGrenadeOrHealingItem`

### 352 `RandomizeInventory`

`1ad: 353 SetUpgradesForNgPlusWeapons`, `837: 351 SelectItemReplacement`, `8a6: 351 SelectItemReplacement`

### 355 `DisableBalancedCTWFromTweaks`

`26: 354 ConvertToYesNo`, `41: 243 SetIniValue`

### 356 `SetExtraOptions`

`1de: 355 DisableBalancedCTWFromTweaks`, `ba8: 244 UpdateIniKey`

### 357 `ToggleEnterRoomsWithoutAshleyOption`

`20: 243 SetIniValue`

### 358 `SetSelectedRooms`

`237: 791 get_ChosenBoss`, `244: 791 get_ChosenBoss`, `388: 363 IsR21dEnabled`, `42e: 364 IsR317Enabled`, `486: 365 IsR31bEnabled`, `4de: 366 IsR320Enabled`, `536: 367 IsR324Enabled`, `5b2: 368 IsR328Enabled`

### 360 `MainDoorRandomizer`

`2: 359 BoatFix`, `9: 358 SetSelectedRooms`, `be: 357 ToggleEnterRoomsWithoutAshleyOption`, `1e0: 73 Initialize`, `1ea: 74 Log`, `283: 74 Log`, `2b7: 152 .ctor`, `2be: 158 SetKeyItemRequired`, `2cf: 157 SetAllowMoreLoops`, `2d5: 72 SetDebugLogging`, `2db: 181 DetectAmbiguousReturnFiles`, `2e3: 162 SetMaxStraightPaths`, `2eb: 161 SetMainPathLength`, `2f1: 168 LoadRoomData`, `2f7: 167 ForceMirrorLinks`, `30d: 74 Log`, `314: 174 CreateShuffledPath`, `321: 176 CreateSecondaryPaths`, `327: 180 WriteUsedRoomList`, `32d: 182 ExportPathSegments`, `332: 186 SaveChanges`, `33c: 74 Log`, `341: 62 ProcessFilesAndRepack`

### 361 `SetDefaultValues`

`21f: 389 RefreshEnemyRatioLabels`, `225: 381 RefreshShieldRatioLabel`, `22b: 417 UpdateEnemyVarietyLabel`, `231: 407 RefreshPesetaAmountLabel`, `237: 419 UpdateItemDropLabels`, `23d: 441 RefreshItemPesetaDropRatioLabel`, `243: 447 RefreshYellowHerbAmountLabel`, `249: 379 RefreshForceHandgunCheckBox`, `24f: 380 RefreshPreventSameWeaponKindCheckBox`, `255: 450 RefreshRandomizeItemsCheckBox`, `25b: 435 RefreshItemCheckBoxes`, `261: 443 RefreshAverageRoomsNumericUpDown`, `267: 445 RefreshStraightBranchesNumericUpDown`, `26d: 449 RefreshDoorRandoCheckBoxes`, `273: 465 RefreshHPIncrementComboBoxStatus`, `28f: 455 RefreshSaveSettingsButton`, `295: 468 AlignLabelsToControls`

### 362 `GenerateSeedButtonClick`

`1e: 252 CheckIfQingshengDLLFilesFound`, `cd: 453 CheckForValidFileNameAndSave`, `f9: 797 .ctor`, `13c: 247 RestoreFiles`, `156: 344 RandomizeEnemies`, `182: 346 RandomizeEnemyHealth`, `24a: 352 RandomizeInventory`, `265: 350 RandomizeMerchant`, `26e: 347 RandomizeWeaponUpgrades`, `28d: 360 MainDoorRandomizer`, `2f6: 356 SetExtraOptions`, `366: 262 MainItemRandomizer`, `430: 192 GetMessage`, `435: 64 .ctor`

### 369 `LoadSettings`

`ea: 235 GetAndSetSelectedLanguageFromSettings`, `10c: 239 AvailableColorList`, `11b: 241 SetNewColor`, `319: 370 RefreshAllUIFeedback`, `351: 192 GetMessage`, `391: 234 SetSelectedLanguage`, `3b3: 233 GetPreviousLanguageFromFile`, `3c0: 369 LoadSettings`

### 370 `RefreshAllUIFeedback`

`1: 389 RefreshEnemyRatioLabels`, `7: 381 RefreshShieldRatioLabel`, `d: 417 UpdateEnemyVarietyLabel`, `13: 407 RefreshPesetaAmountLabel`, `19: 419 UpdateItemDropLabels`, `1f: 441 RefreshItemPesetaDropRatioLabel`, `25: 447 RefreshYellowHerbAmountLabel`, `2b: 443 RefreshAverageRoomsNumericUpDown`, `31: 445 RefreshStraightBranchesNumericUpDown`, `37: 465 RefreshHPIncrementComboBoxStatus`

### 371 `SaveSettings`

`367: 192 GetMessage`

### 375 `DisableNonVrTabButtons`

`1: 374 DisableNonVrTabOptions`

### 376 `.ctor`

`7: 470 InitializeComponent`, `22: 375 DisableNonVrTabButtons`, `42: 190 SetPaths`, `4d: 236 ExtractStringsForLocalization`, `53: 234 SetSelectedLanguage`, `5e: 241 SetNewColor`, `70: 372 RefreshProfileList`, `76: 361 SetDefaultValues`, `8d: 371 SaveSettings`, `ba: 369 LoadSettings`, `cb: 377 TrimToLatestSlash`

### 387 `WeaponPoolCheckedListBoxSelectedIndexChanged`

`1: 379 RefreshForceHandgunCheckBox`, `7: 380 RefreshPreventSameWeaponKindCheckBox`

### 388 `StartingWeaponsChanceTrackBarScroll`

`1: 379 RefreshForceHandgunCheckBox`

### 390 `SalvadorToVillagerRatioTrackBarScroll`

`1: 389 RefreshEnemyRatioLabels`

### 391 `GarradorToZealotRatioTrackBarScroll`

`1: 389 RefreshEnemyRatioLabels`

### 392 `JjToMilitaryRatioTrackBarScroll`

`1: 389 RefreshEnemyRatioLabels`

### 393 `MegaToMilitaryRatioTrackBarScroll`

`1: 389 RefreshEnemyRatioLabels`

### 394 `HammerManToMilitaryRatioTrackBarScroll`

`1: 389 RefreshEnemyRatioLabels`

### 395 `ShieldRatioTrackBarScroll`

`1: 381 RefreshShieldRatioLabel`

### 406 `RestoreGameButtonClick`

`10: 247 RestoreFiles`

### 408 `PesetaAmountTrackBarScroll`

`1: 407 RefreshPesetaAmountLabel`

### 409 `EnemyPoolCheckedListBoxSelectedValueChanged`

`1: 378 RefreshGenerateButton`

### 410 `RerollEnemiesButtonClick`

`13: 251 CopyEslFiles`, `27: 797 .ctor`, `2d: 344 RandomizeEnemies`, `36: 346 RandomizeEnemyHealth`, `4a: 359 BoatFix`, `6f: 192 GetMessage`

### 415 `MainFormLoad`

`31: 835 .ctor`, `4f: 837 .ctor`, `91: 838 <MainFormLoad>b__0`, `b2: 836 <MainFormLoad>b__1`

### 416 `EnemyPoolCheckedListBoxSelectedIndexChanged`

`10: 299 IsFlyingNovistadorEnabled`

### 418 `enemyVarietyTrackBar_Scroll`

`1: 417 UpdateEnemyVarietyLabel`

### 420 `handgunAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 421 `shotgunShellsTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 422 `tmpAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 423 `rifleAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 424 `magnumAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 425 `mineDartsTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 426 `chicagoTwAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 427 `HandCannonAmmoTrackBar_Scroll`

`1: 419 UpdateItemDropLabels`

### 436 `randomizeDoorsCheckBox_CheckedChanged`

`1: 450 RefreshRandomizeItemsCheckBox`, `7: 435 RefreshItemCheckBoxes`

### 439 `languageComboBox_SelectedIndexChanged`

`a8: 750 LoadLanguage`, `ae: 238 ApplyLocalization`, `243: 389 RefreshEnemyRatioLabels`, `249: 381 RefreshShieldRatioLabel`, `24f: 417 UpdateEnemyVarietyLabel`, `255: 407 RefreshPesetaAmountLabel`, `25b: 441 RefreshItemPesetaDropRatioLabel`, `261: 447 RefreshYellowHerbAmountLabel`, `267: 419 UpdateItemDropLabels`, `26d: 234 SetSelectedLanguage`, `273: 468 AlignLabelsToControls`

### 440 `itemPesetaDropRatioTrackBar_Scroll`

`1: 441 RefreshItemPesetaDropRatioLabel`

### 442 `pathLengthCheckBox_CheckedChanged`

`1: 443 RefreshAverageRoomsNumericUpDown`

### 444 `straightBranchesCheckBox_CheckedChanged`

`1: 445 RefreshStraightBranchesNumericUpDown`

### 446 `yellowHerbAmountTrackBar_Scroll`

`1: 447 RefreshYellowHerbAmountLabel`

### 448 `assignmentLeonModeCheckBox_CheckedChanged`

`1: 449 RefreshDoorRandoCheckBoxes`

### 452 `profileListComboBox_SelectedIndexChanged`

`5b: 369 LoadSettings`

### 453 `CheckForValidFileNameAndSave`

`60: 192 GetMessage`, `81: 371 SaveSettings`, `9d: 371 SaveSettings`, `b2: 371 SaveSettings`, `da: 372 RefreshProfileList`

### 454 `saveSettingsButton_Click`

`3: 453 CheckForValidFileNameAndSave`

### 456 `profileListComboBox_DropDown`

`c: 372 RefreshProfileList`

### 457 `profileNameTextBox_TextChanged`

`1: 455 RefreshSaveSettingsButton`

### 458 `CreatePak`

`41: 377 TrimToLatestSlash`, `68: 245 CopyFolder`

### 459 `ProcessObbFile`

`83: 377 TrimToLatestSlash`, `fb: 460 Run7zCommand`, `110: 377 TrimToLatestSlash`, `132: 460 Run7zCommand`

### 461 `vrEnemyRandoButton_Click`

`bd: 453 CheckForValidFileNameAndSave`, `107: 247 RestoreFiles`, `110: 797 .ctor`, `116: 344 RandomizeEnemies`, `12c: 346 RandomizeEnemyHealth`, `167: 458 CreatePak`, `197: 459 ProcessObbFile`, `1b7: 192 GetMessage`

### 463 `switchColorButton_Click`

`1: 240 CycleBackgroundColor`

### 464 `progressiveHpCheckBox_CheckedChanged`

`1: 465 RefreshHPIncrementComboBoxStatus`

### 468 `AlignLabelsToControls`

`e: 466 AlignCenterToRightEdge`, `21: 467 AlignCenterToLeftEdge`, `34: 466 AlignCenterToRightEdge`, `47: 467 AlignCenterToLeftEdge`, `5a: 466 AlignCenterToRightEdge`, `6d: 467 AlignCenterToLeftEdge`, `80: 466 AlignCenterToRightEdge`, `93: 467 AlignCenterToLeftEdge`

### 470 `InitializeComponent`

`1401: 432 toolTip1_Draw_1`, `1418: 431 toolTip1_Popup_1`, `14f1: 386 RandomizeMerchantStockCheckBoxCheckedChanged`, `15cd: 400 RandomHerbGrenadeCheckBoxCheckedChanged`, `27b2: 464 progressiveHpCheckBox_CheckedChanged`, `3014: 405 RandomizeEnemiesCheckBoxCheckedChanged`, `30d9: 410 RerollEnemiesButtonClick`, `32ea: 436 randomizeDoorsCheckBox_CheckedChanged`, `34ed: 442 pathLengthCheckBox_CheckedChanged`, `35ab: 444 straightBranchesCheckBox_CheckedChanged`, `3684: 404 RandomLeonHealthCheckBoxCheckedChanged`, `376c: 383 KnifeDamageCheckBoxCheckedChanged`, `3854: 384 ShieldResCheckBoxCheckedChanged`, `3943: 385 SetPlagaCheckBoxCheckedChanged`, `3cc5: 396 SeedHashCheckBoxCheckedChanged`, `3d9e: 437 randomizeKeyItemsCheckBox_CheckedChanged`, `43c4: 451 setAshleyStartingHealthCheckBox_CheckedChanged`, `471d: 461 vrEnemyRandoButton_Click`, `49ad: 429 limitEnemyVarietyLabel_MouseLeave`, `49c4: 428 limitEnemyVarietyLabel_MouseHover`, `5902: 401 RandomAttacheCasePriceCheckBoxCheckedChanged`, `5bff: 399 RandomWeaponPriceCheckBoxCheckedChanged`, `5e59: 387 WeaponPoolCheckedListBoxSelectedIndexChanged`, `6242: 388 StartingWeaponsChanceTrackBarScroll`, `638d: 382 RandomInventoryCheckBoxCheckedChanged`, `a0b8: 414 PlagaRatioTrackBarScroll`, `a152: 413 HelmetGanadoRatioTrackBarScroll`, `a285: 395 ShieldRatioTrackBarScroll`, `a5dd: 394 HammerManToMilitaryRatioTrackBarScroll`, `a678: 393 MegaToMilitaryRatioTrackBarScroll`, `a713: 392 JjToMilitaryRatioTrackBarScroll`, `a7ae: 391 GarradorToZealotRatioTrackBarScroll`, `a84a: 390 SalvadorToVillagerRatioTrackBarScroll`, `ac18: 416 EnemyPoolCheckedListBoxSelectedIndexChanged`, `ac2f: 409 EnemyPoolCheckedListBoxSelectedValueChanged`, `ae63: 411 EnemiesTabMouseClick`, `b3f7: 418 enemyVarietyTrackBar_Scroll`, `b603: 433 doorTab_MouseClick`, `b956: 448 assignmentLeonModeCheckBox_CheckedChanged`, `bdf4: 463 switchColorButton_Click`, `bf1c: 439 languageComboBox_SelectedIndexChanged`, `c7c7: 454 saveSettingsButton_Click`, `c839: 457 profileNameTextBox_TextChanged`, `cb19: 406 RestoreGameButtonClick`, `cbcb: 397 AboutButtonClick`, `cc8c: 362 GenerateSeedButtonClick`, `ce1f: 456 profileListComboBox_DropDown`, `ce36: 452 profileListComboBox_SelectedIndexChanged`, `cffc: 434 tabControl1_SelectedIndexChanged`, `d013: 462 tabControl1_Selecting`, `f6e6: 412 ItemTabMouseClick`, `f8d7: 446 yellowHerbAmountTrackBar_Scroll`, `fafd: 440 itemPesetaDropRatioTrackBar_Scroll`, `fc07: 427 HandCannonAmmoTrackBar_Scroll`, `fd09: 426 chicagoTwAmmoTrackBar_Scroll`, `10035: 425 mineDartsTrackBar_Scroll`, `100e4: 424 magnumAmmoTrackBar_Scroll`, `10193: 423 rifleAmmoTrackBar_Scroll`, `1023a: 422 tmpAmmoTrackBar_Scroll`, `102e9: 421 shotgunShellsTrackBar_Scroll`, `10399: 420 handgunAmmoTrackBar_Scroll`, `1068c: 408 PesetaAmountTrackBarScroll`, `1074f: 438 randomizeItemsCheckBox_CheckedChanged`, `10816: 415 MainFormLoad`

### 471 `.cctor`

`0: 280 LoadEnemyDropWhitelistFromFile`

### 472 `Main`

`2d: 376 .ctor`

### 476 `.cctor`

`0: 475 .ctor`

### 542 `<FindTriggerByEventNumber>b__0`

`1: 100 get_EventNumber`

### 550 `.cctor`

`0: 551 .ctor`

### 552 `<CreateShuffledPath>b__48_0`

`1: 137 get_IsSingleDoorRoom`, `9: 139 get_IsSecondaryExclusiveOneWay`

### 553 `<CreateShuffledPath>b__48_4`

`4: 123 get_RoomId`

### 554 `<CreateShuffledPath>b__48_1`

`1: 123 get_RoomId`

### 555 `<CreateMandatoryStraightPaths>b__49_4`

`1: 123 get_RoomId`

### 556 `<CreateMandatoryStraightPaths>b__49_0`

`1: 129 get_AvailableDoors`

### 557 `<CreateMandatoryStraightPaths>b__49_1`

`1: 131 get_UsedDoors`

### 558 `<CreateMandatoryStraightPaths>b__49_2`

`1: 137 get_IsSingleDoorRoom`

### 559 `<CreateMandatoryStraightPaths>b__49_7`

`1: 123 get_RoomId`

### 560 `<CreateSecondaryPaths>b__50_1`

`1: 123 get_RoomId`

### 561 `<CreateSecondaryPaths>b__50_3`

`1: 135 get_IsOneWayRoom`

### 562 `<CreateSecondaryPaths>b__50_4`

`1: 139 get_IsSecondaryExclusiveOneWay`

### 563 `<CreateSecondaryPaths>b__50_7`

`1: 137 get_IsSingleDoorRoom`

### 564 `<CreateSecondaryPaths>b__50_8`

`1: 129 get_AvailableDoors`

### 565 `<CreateSecondaryPaths>b__50_9`

`1: 123 get_RoomId`

### 566 `<CreateSecondaryPaths>b__50_11`

`1: 135 get_IsOneWayRoom`, `e: 123 get_RoomId`, `1a: 682 .ctor`, `27: 123 get_RoomId`, `37: 129 get_AvailableDoors`, `3d: 683 <CreateSecondaryPaths>b__22`, `4f: 129 get_AvailableDoors`, `5b: 123 get_RoomId`, `69: 699 .ctor`, `71: 87 get_EligibleSourceEvents`, `7c: 129 get_AvailableDoors`, `82: 700 <CreateSecondaryPaths>b__23`, `99: 123 get_RoomId`, `a8: 74 Log`

### 567 `<CreateSecondaryPaths>b__50_25`

`1: 123 get_RoomId`

### 568 `<CreateSecondaryPaths>b__50_27`

`1: 100 get_EventNumber`

### 570 `<CreateSecondaryPaths>b__50_13`

`1: 135 get_IsOneWayRoom`, `9: 139 get_IsSecondaryExclusiveOneWay`

### 571 `<CreateSecondaryPaths>b__50_14`

`6: 123 get_RoomId`

### 572 `<CreateSecondaryPaths>b__50_35`

`1: 137 get_IsSingleDoorRoom`

### 573 `<CreateSecondaryPaths>b__50_15`

`6: 123 get_RoomId`

### 574 `<CreateSecondaryPaths>b__50_18`

`6: 123 get_RoomId`

### 575 `<LogAvailableDoorsSummary>b__51_0`

`1: 123 get_RoomId`

### 576 `<LogAvailableDoorsSummary>b__51_12`

`1: 100 get_EventNumber`

### 581 `<LogAvailableDoorsSummary>b__51_5`

`1: 100 get_EventNumber`

### 588 `<LogUnusedRooms>b__53_0`

`1: 131 get_UsedDoors`

### 589 `<LogUnusedRooms>b__53_1`

`1: 123 get_RoomId`

### 590 `<WriteUsedRoomList>b__54_1`

`1: 123 get_RoomId`

### 593 `<FindPathToTarget>b__57_0`

`18: 100 get_EventNumber`, `31: 102 get_TriggerType`

### 595 `<ApplyDependencyCleanup>b__0`

`1: 100 get_EventNumber`

### 599 `<SelectEligibleDoor>b__1`

`7: 100 get_EventNumber`

### 601 `<ForceMirrorLinks>b__0`

`1: 100 get_EventNumber`

### 605 `<CreateReturnFiles>b__0`

`1: 100 get_EventNumber`

### 606 `<CreateReturnFiles>b__1`

`1: 102 get_TriggerType`, `23: 114 get_DestinationStage`, `29: 116 get_DestinationRoom`, `2e: 169 GetRoomIdFromStageAndRoomHex`, `3e: 123 get_RoomId`, `71: 170 GetTriggerIdentifier`

### 608 `<CreateShuffledPath>b__3`

`6: 153 get_Rooms`

### 609 `<CreateShuffledPath>b__5`

`6: 153 get_Rooms`, `1f: 153 get_Rooms`, `3d: 153 get_Rooms`

### 610 `<CreateShuffledPath>b__6`

`6: 153 get_Rooms`

### 612 `<CreateShuffledPath>b__8`

`7: 123 get_RoomId`

### 613 `<CreateShuffledPath>b__11`

`0: 629 .ctor`, `1f: 630 <CreateShuffledPath>b__14`

### 614 `<CreateShuffledPath>b__15`

`7: 123 get_RoomId`

### 615 `<CreateShuffledPath>b__13`

`b: 123 get_RoomId`, `16: 100 get_EventNumber`

### 617 `<CreateShuffledPath>b__2`

`b: 123 get_RoomId`, `16: 100 get_EventNumber`

### 619 `<CreateShuffledPath>b__9`

`1: 100 get_EventNumber`, `c: 90 get_ExitEvent`

### 620 `<CreateShuffledPath>b__10`

`1: 100 get_EventNumber`, `c: 96 get_DestinationEventToBlock`

### 622 `<CreateShuffledPath>b__24`

`b: 123 get_RoomId`, `22: 123 get_RoomId`, `2c: 85 get_EligibleDestinationEvents`, `32: 100 get_EventNumber`

### 624 `<CreateShuffledPath>b__25`

`1: 123 get_RoomId`

### 625 `<CreateShuffledPath>b__26`

`1: 100 get_EventNumber`, `c: 90 get_ExitEvent`

### 627 `<CreateShuffledPath>b__12`

`6: 123 get_RoomId`, `1a: 123 get_RoomId`, `30: 153 get_Rooms`

### 628 `<CreateShuffledPath>b__19`

`b: 123 get_RoomId`, `16: 100 get_EventNumber`

### 630 `<CreateShuffledPath>b__14`

`1: 94 get_DestinationRoom`, `c: 123 get_RoomId`, `19: 92 get_SourceRoomId`, `29: 123 get_RoomId`

### 632 `<CreateShuffledPath>b__16`

`1: 100 get_EventNumber`

### 634 `<CreateShuffledPath>b__17`

`7: 100 get_EventNumber`

### 636 `<CreateShuffledPath>b__18`

`1: 100 get_EventNumber`

### 638 `<CreateShuffledPath>b__20`

`1: 123 get_RoomId`

### 640 `<CreateShuffledPath>b__21`

`1: 123 get_RoomId`

### 642 `<CreateShuffledPath>b__23`

`b: 123 get_RoomId`, `24: 123 get_RoomId`, `2f: 100 get_EventNumber`

### 644 `<CreateMandatoryStraightPaths>b__3`

`7: 123 get_RoomId`

### 645 `<CreateMandatoryStraightPaths>b__8`

`0: 652 .ctor`, `19: 153 get_Rooms`, `24: 653 <CreateMandatoryStraightPaths>b__11`

### 647 `<CreateMandatoryStraightPaths>b__5`

`1: 123 get_RoomId`

### 649 `<CreateMandatoryStraightPaths>b__6`

`1: 127 get_Triggers`

### 650 `<CreateMandatoryStraightPaths>b__9`

`0: 654 .ctor`, `23: 153 get_Rooms`, `2e: 655 <CreateMandatoryStraightPaths>b__12`, `3e: 123 get_RoomId`

### 651 `<CreateMandatoryStraightPaths>b__10`

`1: 127 get_Triggers`

### 653 `<CreateMandatoryStraightPaths>b__11`

`1: 127 get_Triggers`

### 655 `<CreateMandatoryStraightPaths>b__12`

`1: 127 get_Triggers`

### 657 `<CreateMandatoryStraightPaths>b__13`

`6: 85 get_EligibleDestinationEvents`, `c: 100 get_EventNumber`

### 658 `<CreateMandatoryStraightPaths>b__14`

`f: 87 get_EligibleSourceEvents`, `15: 100 get_EventNumber`

### 661 `<CreateSecondaryPaths>b__0`

`1: 127 get_Triggers`, `12: 662 <CreateSecondaryPaths>b__21`

### 663 `<CreateSecondaryPaths>b__2`

`1: 129 get_AvailableDoors`, `c: 131 get_UsedDoors`, `20: 123 get_RoomId`, `2d: 135 get_IsOneWayRoom`, `35: 137 get_IsSingleDoorRoom`, `43: 123 get_RoomId`

### 664 `<CreateSecondaryPaths>b__5`

`7: 123 get_RoomId`

### 665 `<CreateSecondaryPaths>b__6`

`1: 135 get_IsOneWayRoom`, `9: 137 get_IsSingleDoorRoom`, `17: 123 get_RoomId`, `24: 129 get_AvailableDoors`

### 666 `<CreateSecondaryPaths>b__10`

`1: 123 get_RoomId`

### 667 `<CreateSecondaryPaths>b__12`

`0: 701 .ctor`, `13: 153 get_Rooms`, `1e: 702 <CreateSecondaryPaths>b__24`

### 668 `<CreateSecondaryPaths>b__33`

`c: 123 get_RoomId`

### 669 `<CreateSecondaryPaths>b__34`

`1: 129 get_AvailableDoors`, `12: 670 <CreateSecondaryPaths>b__37`

### 671 `<CreateSecondaryPaths>b__36`

`1: 123 get_RoomId`, `13: 123 get_RoomId`

### 676 `<CreateSecondaryPaths>b__16`

`1: 127 get_Triggers`, `12: 677 <CreateSecondaryPaths>b__46`

### 678 `<CreateSecondaryPaths>b__17`

`0: 686 .ctor`, `1a: 129 get_AvailableDoors`, `20: 687 <CreateSecondaryPaths>b__47`

### 679 `<CreateSecondaryPaths>b__19`

`1: 127 get_Triggers`, `12: 680 <CreateSecondaryPaths>b__48`

### 681 `<CreateSecondaryPaths>b__20`

`0: 688 .ctor`, `1a: 129 get_AvailableDoors`, `20: 689 <CreateSecondaryPaths>b__49`

### 683 `<CreateSecondaryPaths>b__22`

`7: 100 get_EventNumber`

### 685 `<CreateSecondaryPaths>b__43`

`7: 100 get_EventNumber`

### 687 `<CreateSecondaryPaths>b__47`

`23: 123 get_RoomId`, `2e: 100 get_EventNumber`

### 689 `<CreateSecondaryPaths>b__49`

`25: 123 get_RoomId`, `2f: 87 get_EligibleSourceEvents`, `3a: 100 get_EventNumber`

### 691 `<CreateSecondaryPaths>b__50`

`1: 127 get_Triggers`

### 693 `<CreateSecondaryPaths>b__51`

`1: 127 get_Triggers`

### 695 `<CreateSecondaryPaths>b__52`

`1: 127 get_Triggers`

### 696 `<CreateSecondaryPaths>b__53`

`1: 127 get_Triggers`

### 698 `<CreateSecondaryPaths>b__54`

`1: 127 get_Triggers`

### 700 `<CreateSecondaryPaths>b__23`

`7: 100 get_EventNumber`

### 702 `<CreateSecondaryPaths>b__24`

`1: 127 get_Triggers`

### 704 `<CreateSecondaryPaths>b__26`

`0: 705 .ctor`, `18: 153 get_Rooms`, `23: 706 <CreateSecondaryPaths>b__29`, `33: 123 get_RoomId`, `3e: 123 get_RoomId`

### 706 `<CreateSecondaryPaths>b__29`

`1: 127 get_Triggers`

### 708 `<CreateSecondaryPaths>b__30`

`7: 123 get_RoomId`

### 710 `<CreateSecondaryPaths>b__31`

`7: 100 get_EventNumber`

### 713 `<CreateSecondaryPaths>b__32`

`1: 127 get_Triggers`

### 715 `<CreateSecondaryPaths>b__44`

`23: 85 get_EligibleDestinationEvents`, `29: 100 get_EventNumber`

### 716 `<CreateSecondaryPaths>b__45`

`2c: 87 get_EligibleSourceEvents`, `32: 100 get_EventNumber`

### 718 `<LogUnusedRooms>b__2`

`6: 87 get_EligibleSourceEvents`, `c: 100 get_EventNumber`

### 719 `<LogUnusedRooms>b__3`

`6: 85 get_EligibleDestinationEvents`, `c: 100 get_EventNumber`

### 720 `.cctor`

`0: 721 .ctor`

### 726 `.cctor`

`0: 727 .ctor`

### 730 `<FindOffsetsInternal>b__13_0`

`2: 198 get_StageId`, `f: 199 get_RoomId`

### 732 `<ProcessEslDirectory>b__14_2`

`12: 211 GetRoomKey`

### 736 `<ProcessEslDirectory>b__0`

`12: 212 GetRecordData`

### 737 `.cctor`

`0: 738 .ctor`

### 741 `.cctor`

`0: 742 .ctor`

### 745 `.cctor`

`0: 746 .ctor`

### 765 `.cctor`

`b: 764 .ctor`, `20: 764 .ctor`, `35: 764 .ctor`, `4a: 764 .ctor`, `5f: 764 .ctor`, `74: 764 .ctor`, `89: 764 .ctor`, `9e: 764 .ctor`, `b3: 764 .ctor`, `c8: 764 .ctor`, `de: 764 .ctor`, `f3: 764 .ctor`, `108: 764 .ctor`, `11d: 764 .ctor`, `132: 764 .ctor`, `148: 764 .ctor`, `15d: 764 .ctor`

### 772 `.cctor`

`9: 767 .ctor`, `24: 767 .ctor`, `3f: 767 .ctor`, `5a: 767 .ctor`, `75: 767 .ctor`, `90: 767 .ctor`, `ab: 767 .ctor`, `c6: 767 .ctor`, `e1: 767 .ctor`, `fc: 767 .ctor`, `117: 767 .ctor`, `132: 767 .ctor`, `150: 767 .ctor`, `16b: 767 .ctor`, `186: 767 .ctor`, `1a1: 767 .ctor`, `1bc: 767 .ctor`, `1d7: 767 .ctor`, `1f1: 767 .ctor`, `208: 767 .ctor`, `21b: 767 .ctor`, `232: 767 .ctor`, `249: 767 .ctor`, `264: 767 .ctor`, `27f: 767 .ctor`, `29a: 767 .ctor`, `2b5: 767 .ctor`, `2d0: 767 .ctor`, `2eb: 767 .ctor`, `306: 767 .ctor`, `324: 767 .ctor`, `33b: 767 .ctor`, `353: 767 .ctor`, `36e: 767 .ctor`, `38c: 767 .ctor`, `3aa: 767 .ctor`, `3c4: 767 .ctor`, `3de: 767 .ctor`, `3f8: 767 .ctor`, `410: 767 .ctor`, `42b: 767 .ctor`, `446: 767 .ctor`, `461: 767 .ctor`, `47c: 767 .ctor`, `49a: 767 .ctor`, `4b8: 767 .ctor`, `4cb: 767 .ctor`, `4dd: 767 .ctor`, `4ef: 767 .ctor`, `502: 767 .ctor`, `515: 767 .ctor`, `527: 767 .ctor`, `53a: 767 .ctor`, `54d: 767 .ctor`, `560: 767 .ctor`, `57e: 767 .ctor`, `592: 769 .ctor`, `5a6: 769 .ctor`, `5ba: 769 .ctor`, `5cb: 769 .ctor`, `5dc: 769 .ctor`, `5ed: 769 .ctor`, `5fe: 769 .ctor`, `612: 769 .ctor`, `626: 769 .ctor`, `63a: 769 .ctor`, `64e: 769 .ctor`, `662: 769 .ctor`, `676: 769 .ctor`, `68a: 769 .ctor`, `69e: 769 .ctor`, `6b2: 769 .ctor`, `6c6: 769 .ctor`, `6da: 769 .ctor`, `6ee: 769 .ctor`, `6ff: 769 .ctor`, `713: 769 .ctor`, `724: 769 .ctor`, `735: 769 .ctor`, `749: 769 .ctor`, `75a: 769 .ctor`, `775: 767 .ctor`, `786: 769 .ctor`, `797: 769 .ctor`, `7a8: 769 .ctor`, `7b9: 769 .ctor`, `7ca: 769 .ctor`, `7db: 769 .ctor`, `7ec: 769 .ctor`, `800: 769 .ctor`, `814: 769 .ctor`, `828: 769 .ctor`, `83c: 769 .ctor`, `850: 769 .ctor`, `861: 769 .ctor`, `872: 769 .ctor`, `883: 769 .ctor`, `89c: 768 .ctor`, `8b5: 768 .ctor`, `8c6: 769 .ctor`, `8d7: 769 .ctor`, `8f0: 768 .ctor`, `909: 768 .ctor`, `91f: 768 .ctor`, `938: 768 .ctor`, `951: 768 .ctor`, `96a: 768 .ctor`, `983: 768 .ctor`, `994: 769 .ctor`, `9a5: 769 .ctor`, `9b6: 769 .ctor`, `9cf: 768 .ctor`, `9e5: 768 .ctor`, `9fb: 768 .ctor`, `a11: 768 .ctor`, `a27: 768 .ctor`, `a38: 769 .ctor`, `a49: 769 .ctor`, `a62: 768 .ctor`, `a76: 769 .ctor`, `a8c: 768 .ctor`, `aa0: 769 .ctor`, `ab4: 769 .ctor`, `acd: 768 .ctor`, `ae6: 768 .ctor`, `aff: 768 .ctor`, `b18: 768 .ctor`, `b2e: 768 .ctor`, `b47: 768 .ctor`, `b58: 769 .ctor`

### 773 `.ctor`

`1: 766 .ctor`

### 774 `.cctor`

`24: 773 .ctor`, `52: 773 .ctor`, `80: 773 .ctor`, `af: 773 .ctor`, `dd: 773 .ctor`, `10b: 773 .ctor`, `139: 773 .ctor`, `16a: 773 .ctor`, `198: 773 .ctor`, `1c6: 773 .ctor`, `1f4: 773 .ctor`, `222: 773 .ctor`, `24c: 773 .ctor`, `279: 773 .ctor`, `2a4: 773 .ctor`, `2ce: 773 .ctor`

### 775 `ParseRoomFile`

`14: 872 <ParseRoomFile>b__0_0`, `38: 873 <ParseRoomFile>b__0_1`, `5c: 874 <ParseRoomFile>b__0_2`

### 778 `.ctor`

`4a: 268 GetFullItaPath`

### 779 `.ctor`

`9: 778 .ctor`

### 780 `.ctor`

`8: 779 .ctor`

### 800 `.cctor`

`34: 798 .ctor`, `72: 798 .ctor`, `b1: 798 .ctor`, `f0: 798 .ctor`, `130: 798 .ctor`, `16e: 798 .ctor`, `1ad: 798 .ctor`, `1ec: 798 .ctor`, `22b: 798 .ctor`, `26a: 798 .ctor`, `2a8: 798 .ctor`, `2e7: 798 .ctor`, `326: 798 .ctor`, `366: 798 .ctor`, `3a6: 798 .ctor`, `3e7: 798 .ctor`, `427: 798 .ctor`, `467: 798 .ctor`, `4a8: 798 .ctor`, `4e6: 798 .ctor`, `524: 798 .ctor`, `562: 798 .ctor`, `5a0: 798 .ctor`, `5de: 798 .ctor`, `61c: 798 .ctor`, `65a: 798 .ctor`, `698: 798 .ctor`, `6d6: 798 .ctor`, `715: 798 .ctor`, `74c: 798 .ctor`, `783: 798 .ctor`, `7bb: 798 .ctor`, `7f2: 798 .ctor`, `82d: 798 .ctor`, `865: 798 .ctor`, `89d: 798 .ctor`, `8d5: 798 .ctor`, `90d: 798 .ctor`, `944: 798 .ctor`, `97b: 798 .ctor`, `9b2: 798 .ctor`, `9ed: 798 .ctor`, `a24: 798 .ctor`, `a5c: 798 .ctor`, `a94: 798 .ctor`, `acd: 798 .ctor`, `b06: 798 .ctor`, `b42: 799 .ctor`, `b7f: 799 .ctor`, `bb6: 798 .ctor`, `bee: 798 .ctor`, `c26: 798 .ctor`, `c5f: 798 .ctor`, `c98: 798 .ctor`, `cd0: 798 .ctor`, `d0b: 798 .ctor`, `d46: 798 .ctor`, `d7f: 798 .ctor`, `dbb: 798 .ctor`, `dfb: 798 .ctor`, `e36: 798 .ctor`, `e70: 798 .ctor`, `eab: 798 .ctor`

### 804 `.cctor`

`2b: 801 .ctor`, `60: 801 .ctor`, `96: 801 .ctor`, `cc: 801 .ctor`, `109: 801 .ctor`, `171: 801 .ctor`, `1d9: 801 .ctor`, `217: 801 .ctor`, `255: 801 .ctor`, `2a1: 801 .ctor`, `2de: 801 .ctor`, `30c: 801 .ctor`, `33a: 801 .ctor`, `361: 801 .ctor`, `397: 801 .ctor`, `3be: 801 .ctor`, `3ed: 801 .ctor`, `417: 801 .ctor`, `447: 801 .ctor`, `477: 801 .ctor`, `4a7: 801 .ctor`, `4d7: 801 .ctor`, `4fd: 801 .ctor`, `544: 801 .ctor`, `56b: 801 .ctor`, `593: 801 .ctor`, `5b5: 802 .ctor`, `5d7: 802 .ctor`, `5fa: 802 .ctor`, `621: 802 .ctor`, `644: 802 .ctor`, `667: 802 .ctor`, `68a: 802 .ctor`, `6ad: 802 .ctor`, `6d7: 802 .ctor`, `701: 802 .ctor`, `72b: 802 .ctor`, `74e: 802 .ctor`, `771: 802 .ctor`, `794: 802 .ctor`, `7b7: 802 .ctor`, `7da: 802 .ctor`, `7fd: 802 .ctor`, `820: 802 .ctor`, `844: 803 .ctor`, `868: 803 .ctor`, `88b: 802 .ctor`, `8ae: 802 .ctor`, `8d1: 802 .ctor`, `8f4: 802 .ctor`, `917: 802 .ctor`, `93a: 802 .ctor`, `95d: 802 .ctor`, `980: 802 .ctor`, `9a3: 802 .ctor`, `9ce: 802 .ctor`, `9f1: 802 .ctor`, `a17: 802 .ctor`, `a3e: 802 .ctor`

### 809 `.cctor`

`16: 805 .ctor`, `36: 805 .ctor`, `56: 805 .ctor`, `76: 805 .ctor`, `96: 805 .ctor`, `b6: 805 .ctor`, `d6: 805 .ctor`, `f6: 805 .ctor`, `116: 805 .ctor`, `137: 805 .ctor`, `158: 805 .ctor`, `179: 805 .ctor`, `19a: 805 .ctor`, `1bb: 805 .ctor`, `1dc: 805 .ctor`, `1fd: 805 .ctor`, `21e: 805 .ctor`, `23f: 805 .ctor`, `260: 805 .ctor`, `281: 805 .ctor`, `2a3: 807 .ctor`, `2c5: 807 .ctor`, `2e7: 807 .ctor`, `309: 807 .ctor`, `32b: 807 .ctor`, `34b: 805 .ctor`, `36c: 807 .ctor`, `38c: 805 .ctor`, `3ac: 805 .ctor`, `3cd: 807 .ctor`, `41c: 808 .ctor`, `43c: 805 .ctor`, `45d: 807 .ctor`, `47e: 805 .ctor`, `49f: 805 .ctor`, `4c0: 805 .ctor`, `4e2: 807 .ctor`, `503: 805 .ctor`, `524: 807 .ctor`, `545: 805 .ctor`, `566: 805 .ctor`, `587: 805 .ctor`, `5a8: 805 .ctor`, `5ca: 807 .ctor`, `5ec: 807 .ctor`, `60e: 807 .ctor`, `62f: 805 .ctor`, `650: 805 .ctor`, `672: 807 .ctor`, `693: 805 .ctor`, `6b5: 807 .ctor`, `6d6: 805 .ctor`, `6f7: 805 .ctor`, `718: 805 .ctor`, `74a: 808 .ctor`, `76b: 805 .ctor`, `78c: 805 .ctor`, `7ad: 805 .ctor`, `7cf: 807 .ctor`, `7f0: 805 .ctor`, `812: 807 .ctor`, `833: 805 .ctor`, `853: 805 .ctor`, `873: 805 .ctor`, `894: 807 .ctor`, `8b4: 805 .ctor`, `8d5: 807 .ctor`, `8f5: 805 .ctor`, `915: 805 .ctor`, `937: 807 .ctor`, `958: 805 .ctor`, `979: 805 .ctor`, `99a: 805 .ctor`, `9bb: 805 .ctor`, `9dc: 805 .ctor`, `9fe: 807 .ctor`, `a1f: 805 .ctor`, `a41: 807 .ctor`, `a62: 805 .ctor`, `a83: 805 .ctor`, `aa5: 807 .ctor`, `ac6: 805 .ctor`, `ae8: 807 .ctor`, `b09: 805 .ctor`, `b2a: 805 .ctor`, `b4b: 805 .ctor`, `b6c: 805 .ctor`, `b8d: 805 .ctor`, `bae: 805 .ctor`, `bcf: 805 .ctor`, `bef: 805 .ctor`, `c0f: 805 .ctor`, `c2f: 805 .ctor`, `c4f: 805 .ctor`

### 810 `.cctor`

`0: 811 .ctor`

### 820 `<RandomizeKeyItems>b__50_0`

`0: 761 get_ExcludedKeyItems`

### 830 `<GetSelectedBosses>b__0`

`c: 321 GetSelectedNonGanados`

### 838 `<MainFormLoad>b__0`

`1c: 430 ShowSmartToolTip`

### 855 `System.IDisposable.Dispose`

`24: 858 <>m__Finally2`, `2b: 857 <>m__Finally1`

### 856 `MoveNext`

`9e: 237 GetAllControls`, `eb: 858 <>m__Finally2`, `10f: 857 <>m__Finally1`, `120: 855 System.IDisposable.Dispose`

### 862 `System.Collections.Generic.IEnumerable<System.Windows.Forms.Control>.GetEnumerator`

`23: 854 .ctor`

### 863 `System.Collections.IEnumerable.GetEnumerator`

`1: 862 System.Collections.Generic.IEnumerable<System.Windows.Forms.Control>.GetEnumerator`

### 870 `.cctor`

`0: 871 .ctor`
