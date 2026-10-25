# Bottom navigation refinement

The floating navigation keeps its five destinations, visible labels, and existing
64 dp footprint (88/104 dp for larger text). Its visual treatment is now a solid theme
surface with a 0.6 dp neutral border, 25 dp corners, and a restrained 8 dp shadow.
All icons use the same outlined style and size. Selection uses gold icon ink, primary
label ink, and a small 12 dp engraved line instead of a filled gold capsule.

The selection line follows the pager fraction directly; standalone hosts animate it
for 360 ms. Its position is mirrored for right-to-left layouts. A press scales the
contents by 3.5% and lowers opacity slightly, then releases over 240 ms. The complete
touch target stays still. Navigation retains its click debounce and selection haptic.
Remove Animations snaps selection and removes icon movement.

The dock is a selectable group, each destination exposes the Tab role and selected
state, and visible text supplies its accessible name. Tests cover selected state,
minimum 48 dp targets, both themes, all five selections, right-to-left rendering,
labels at 1×/1.5×/2× text, and the profile action's clearance above the taller dock.
