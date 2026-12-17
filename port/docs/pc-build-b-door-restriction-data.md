# Build B: door-restriction initializer

Source: `DoorRestrictionData` static constructor (MethodDef 99). These are initial data, not a seed result; working pools can be changed later. Event numbers are PC IDs. Absence of a restriction record is different from a record with an empty eligible list. See [door selection](pc-build-b-door-selection.md).

## KeyItemRequiredSourceDoors

- `002e` `r101`: [25]
- `005b` `r118`: [4]
- `0089` `r201`: [33]
- `00b6` `r211`: [0]
- `00f1` `r306`: [4, 5]
- `011e` `r208`: [1]
- `014c` `r20d`: [16]
- `0179` `r31b`: [1]
- `01a6` `r31c`: [0]
- `01d3` `r30d`: [1]
- `0200` `r316`: [1]

## HardcodedPaths

No literal Add entry recorded in this initializer block. Inspect later writers before treating the live collection as empty.

## ForcedMirrorLinks

No literal Add entry recorded in this initializer block. Inspect later writers before treating the live collection as empty.

## IgnoredSourceEvents

- `0230` `r10e`: [4, 5]
- `024e` `r206`: [0, 1, 2]
- `0273` `r214`: [8]
- `028a` `r217`: [7]
- `02a1` `r210`: [3, 4]
- `02bf` `r219`: [2, 3]

## GuaranteedReciprocalPairings

- `02e1` `r204:1`: [1]
- `02ed` `r204:3`: [0]
- `02f9` `r117:0`: [4]
- `0305` `r117:11`: [0]
- `0312` `r206:6`: [16]
- `031e` `r20d:16`: [6]
- `032a` `r210:3`: [4]
- `0336` `r214:2`: [0]
- `0342` `r214:3`: [1]
- `034e` `r219:2`: [3]
- `035a` `r219:4`: [5]
- `0366` `r329:1`: [0]
- `0372` `r329:2`: [1]

## RegularRoomRestrictions

- `039a` `r10a`: [0, 1]
- `03b8` `r11a`: [0, 1]
- `03dd` `r20c`: [0, 1, 2]
- `03fb` `r20f`: [0, 2]
- `0419` `r30b`: [0, 1]
- `0437` `r30e`: [0, 1]
- `045c` `r31d`: [4, 5, 8]
- `047a` `r103`: [0, 1]
- `0498` `r107`: [0, 1]
- `04bd` `r109`: [0, 1, 3]
- `04dc` `r111`: [2, 20]
- `0501` `r119`: [0, 1, 6]
- `051f` `r205`: [0, 1]
- `053d` `r207`: [0, 1]
- `055b` `r219`: [0, 1]
- `0579` `r303`: [0, 1]
- `0597` `r304`: [0, 1]
- `05b5` `r309`: [0, 1]
- `05d3` `r317`: [0, 1]
- `05f2` `r318`: [0, 16]
- `0610` `r321`: [0, 1]
- `062e` `r325`: [0, 1]
- `064c` `r326`: [7, 1]
- `0671` `r330`: [0, 1, 2]

## SecondaryShuffleRestrictions

Not an empty dictionary. At IL 067B the initializer loads `RegularRoomRestrictions`, calls generic MethodSpec 7 (`ToDictionary`) at 0680, and assigns the result at 0685. It therefore starts from the 24 regular-room entries above. This does not prove the two dictionaries stay synchronized after initialization or that nested lists are independently cloned.

## OneWayRoomRestrictions

- `06ea` `r11d`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `074a` `r11e`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `07b9` `r101`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[2, 25]
- `0827` `r118`: EligibleDestinationEvents=[3]; EligibleSourceEvents=[1, 4]
- `0896` `r201`: EligibleDestinationEvents=[6]; EligibleSourceEvents=[7, 33]
- `08f6` `r203`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `0956` `r209`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[0]
- `09e1` `r211`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[0, 2, 3, 11]
- `0a42` `r21a`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[14]
- `0aa3` `r223`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[15]
- `0b1f` `r306`: EligibleDestinationEvents=[1, 3]; EligibleSourceEvents=[4, 5]
- `0b8e` `r225`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[6, 18]
- `0bee` `r10b`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[8]
- `0c4e` `r10c`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[2]
- `0cbc` `r11c`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1, 2]
- `0d2a` `r20a`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[0, 4]
- `0d8a` `r20b`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[0]
- `0dfb` `r20d`: EligibleDestinationEvents=[27]; EligibleSourceEvents=[10, 16]
- `0e5d` `r21d`: EligibleDestinationEvents=[11]; EligibleSourceEvents=[24]
- `0ebd` `r105`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `0f1d` `r202`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `0f9a` `r204`: EligibleDestinationEvents=[3]; EligibleSourceEvents=[0, 4, 24]
- `0ffa` `r213`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `105a` `r214`: EligibleDestinationEvents=[3]; EligibleSourceEvents=[1]
- `10ba` `r217`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `111a` `r218`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `1196` `r220`: EligibleDestinationEvents=[1, 4]; EligibleSourceEvents=[1, 4]
- `11f6` `r224`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `1256` `r301`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `12c4` `r305`: EligibleDestinationEvents=[5]; EligibleSourceEvents=[0, 1]
- `1324` `r311`: EligibleDestinationEvents=[8]; EligibleSourceEvents=[0]
- `1384` `r31b`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `13e4` `r320`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `1444` `r331`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `14a4` `r113`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[2]
- `1504` `r208`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `1573` `r30d`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1, 26]
- `15d3` `r316`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `1633` `r31c`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[0]
- `1693` `r327`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]
- `16f3` `r228`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[2]
- `1753` `r324`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[1]

## SingleDoorRestrictions

- `17bd` `r10d`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `181d` `r10e`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `187d` `r11f`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `18dd` `r20e`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `193d` `r40e`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `199d` `r100`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `19fd` `r104`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1a5d` `r106`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1abd` `r212`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1b1d` `r215`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1b7d` `r216`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1bdd` `r229`: EligibleDestinationEvents=[2]; EligibleSourceEvents=[2]
- `1c3d` `r307`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1c9d` `r308`: EligibleDestinationEvents=[0]; EligibleSourceEvents=[0]
- `1cff` `r312`: EligibleDestinationEvents=[26]; EligibleSourceEvents=[26]
- `1d5f` `r112`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[1]
- `1dbf` `r210`: EligibleDestinationEvents=[1]; EligibleSourceEvents=[1]
- `1e21` `r221`: EligibleDestinationEvents=[27]; EligibleSourceEvents=[27]

## ReturnBypassIdentifiers

- `1e36` `r332:0`: member of the return-bypass set (no numeric payload)
