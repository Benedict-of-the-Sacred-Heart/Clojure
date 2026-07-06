# Agents Guide: Clojure Examples

This repository is a collection of Clojure learning projects and small games, primarily demonstrating Java interoperability for GUI applications.

## How to Run

The project uses the Clojure CLI (`deps.edn`). To run any of the examples, use the `-M` flag with the corresponding namespace:

```bash
clj -M -m <namespace>.core
```

**Examples:**
- Hello World: `clj -M -m hello-world.core`
- Click Game: `clj -M -m game.core`
- Raycaster: `clj -M -m raycaster.core`

## Code Organization

- `src/`: Contains all source code.
- Each subdirectory in `src/` represents a separate project/example.
- The primary entry point for each project is typically `core.clj` within its directory, containing a `-main` function.
- `docs/superpowers/`: Contains design specifications (`specs/`) and implementation plans (`plans/`) for advanced features. Always check here before modifying complex examples to understand the intended design.

## Patterns & Conventions

### Java Interop
The codebase relies heavily on Java interop for graphics and UI:
- **Swing/AWT**: Uses `javax.swing` and `java.awt` for all windows and rendering.
- **Object Creation**: Uses `(ClassName.)` for instantiation.
- **Method Calls**: Uses `.methodName` for calling Java methods on objects.
- **Interfaces**: Uses `reify` to implement Java interfaces (e.g., `ActionListener`, `KeyAdapter`).
- **Class Extension**: Uses `proxy` to extend Java classes (e.g., creating a custom `JPanel` for painting).

### State Management
- **Atoms**: Mutable state (player position, score, game state) is managed using Clojure `atom`s.
- **Encapsulation**: In many examples (like the raycaster), atoms are defined within a `create-game` function scope, creating a closure that encapsulates the game state away from the global namespace.
- **Updates**: Uses `swap!` for atomic updates and `reset!` for direct changes.

### Rendering Loop
For games, a `javax.swing.Timer` is used to drive the game loop, updating state atoms and triggering `repaint()` on the `JPanel`.

## Component Deep Dive: Raycaster
The Raycaster (`src/raycaster/core.clj`) uses a specific rendering pipeline:
1. **`cast-ray`**: Calculates intersection distance, the tile hit, and the wall orientation (`side`: 0 for N/S, 1 for E/W).
2. **`render-view`**: 
   - Iterates through vertical strips (one per pixel width).
   - Samples procedural noise maps from the `textures` atom based on the hit X-coordinate.
   - Applies **Orientation Shading** (darkening one side) and **Distance Fog** (blending to black).
3. **`render-map`**: Renders a 2D top-down view for debugging and navigation.

## Gotchas
- **Namespace Mapping**: Ensure the folder structure in `src/` matches the namespace declaration in the `.clj` files (e.g., `src/game/core.clj` must be `(ns game.core)`).
- **GUI Thread**: GUI initialization must be wrapped in `javax.swing.SwingUtilities/invokeLater` to ensure it runs on the Event Dispatch Thread (EDT).
- **Coordinate Systems**: The raycaster uses a grid-based coordinate system where `(int x)` and `(int y)` map to map indices, but movement uses floating point values for smoothness.
