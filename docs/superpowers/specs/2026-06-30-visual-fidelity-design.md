# Design: Visual Fidelity (Retro-Classic)

## Overview
This design implements a "Retro-Classic" visual overhaul for the Clojure Heist 3D Raycaster. The goal is to move from flat colors to a world with depth, texture, and atmosphere using low-complexity procedural techniques.

## Core Components

### 1. Procedural Texture System
To simulate surfaces without external assets, the game will use pre-generated noise maps.
- **Noise Maps**: At initialization, a small array of colors (e.g., 16x16) will be generated for each wall type (Standard Wall, Gold Goal, Gem).
- **Sampling**: During the `render-view` phase, the vertical line color will be sampled from these noise maps based on the X-coordinate of the wall intersection, creating a grainy, stony surface effect.

### 2. Environmental Depth & Shading
To eliminate the "flat" look of the 3D projection:
- **Orientation Shading**: The renderer will identify if a ray hit a North/South wall or an East/West wall. One orientation will be rendered at 80% brightness, creating artificial corners and depth.
- **Floor/Ceiling Gradients**: Flat gray rectangles will be replaced with vertical linear gradients that fade towards the horizon.

### 3. Lighting Model
A dual-layered lighting system will provide atmosphere without inducing claustrophobia:
- **Distance-Based Fog**: A linear interpolation will fade wall colors toward the background color (black) as distance increases.
- **Light-Zone Mapping**: Specific tiles in the map will act as "Lamp" sources. The brightness of a wall segment will be boosted based on terms of its distance to the nearest lamp, creating pools of light in the maze.

## Implementation Details
- **Initialization**: New `noise-map` data structures will be created during `create-game`.
- **Rendering Loop**: The `render-view` function will be updated to:
    1. Calculate the wall's base color from the noise map.
    2. Apply orientation shading.
    3. Apply distance-based fog.
    4. Apply localized lamp brightness.
- **Performance**: All calculations remain O(num_rays) per frame, ensuring 60fps performance on the JVM.

## Success Criteria
- Walls no longer look like flat colors.
- Depth is perceivable through shading and fog.
- Lighting sources are visible and affect the environment.
- Frame rate remains stable.
