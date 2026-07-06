# Visual Fidelity (Retro-Classic) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Upgrade the Raycaster's visuals from flat colors to a "Retro-Classic" look with procedural textures, depth shading, and atmospheric lighting.

**Architecture:**
The changes are concentrated in `src/raycaster/core.clj`. We will introduce a pre-generated noise system for textures and update the raycasting render loop to apply shading and fog. No new files are required.

**Tech Stack:** Clojure, Java Swing (Graphics2D).

## Global Constraints
- All calculations must remain O(num_rays) per frame to maintain 60fps.
- No external image assets; all textures must be procedurally generated.
- Use existing `world-map` tile IDs (1: wall, 2: goal, 3: gem).

---

### Task 1: Procedural Noise Map Generation
**Files:**
- Modify: `src/raycaster/core.clj`

**Interfaces:**
- Produces: `textures` atom containing a map of tile-type to color-arrays.

- [ ] **Step 1: Implement `generate-noise-map` function**
Create a function that takes a base color and returns an array of 64 colors (8x8) with slight random offsets in brightness.
```clojure
(defn- generate-noise-map [base-color]
  (vec (repeat 64 (let [r (.getRed base-color)
                        g (.getGreen base-color)
                        b (.getB base-color)
                        offset (rand-int 40)]
                    (Color. (+ r offset) (+ g offset) (+ b offset))))))
```

- [ ] **Step 2: Initialize textures in `create-game`**
Create a `textures` atom and populate it for tile types 1, 2, and 3.
```clojure
(let [textures (atom {:wall (generate-noise-map (Color. 100 100 100))
                      :goal (generate-noise-map Color/YELLOW)
                      :gem (generate-noise-map Color/CYAN)})] ...)
```

- [ ] **Step 3: Verify generation**
Add a temporary `println` to verify the texture maps are populated on startup.

- [ ] **Step 4: Commit**
`git commit -m "feat: implement procedural noise map generation"`

---

### Task 2: Orientation Shading & Texture Mapping
**Files:**
- Modify: `src/raycaster/core.clj`

**Interfaces:**
- Consumes: `textures` atom from Task 1.

- [ ] **Step 1: Update `cast-ray` to return wall orientation**
Modify `cast-ray` to return `[dist tile side]` where `side` is 0 for N/S and 1 for E/W.
```clojure
;; Update loop to track if distance was reached via X or Y step
```

- [ ] **Step 2: Implement texture sampling in `render-view`**
Sample the pre-generated noise map using the wall's X-coordinate:
```clojure
(let [tex-map (get @textures (case tile 1 :wall 2 :goal 3 :gem))
      sample-idx (mod (int (* (first (project point w h)) 1.0)) 64)]
  (nth tex-map sample-idx))
```

- [ ] **Step 3: Apply orientation shading**
Multiply the sampled color by 0.8 if `side == 1`.

- [ ] **Step 4: Commit**
`git commit -m "feat: implement wall orientation shading and texture sampling"`

---

### Task 3: Distance Fog & Gradients
**Files:**
- Modify: `src/raycaster/core.clj`

**Interfaces:**
- Consumes: Modified `render-view` from Task 2.

- [ ] **Step 1: Implement distance-based fog**
Linear interpolation between the wall color and black based on `dist`.
```clojure
(defn blend-color [c1 c2 factor]
  (Color. (+ (.getRed c1) (int (* (- (.getRed c2) (.getRed c1)) factor)))
          (+ (.getGreen c1) (int (* (- (.getGreen c2) (.getGreen c1)) factor)))
          (+ (.getB c1) (int (* (- (.getB c2) (.getB c1)) factor)))))
```

- [ ] **Step 2: Implement Floor/Ceiling gradients**
Replace `fillRect` with a loop that draws horizontal lines of varying shades.

- [ ] **Step 3: Commit**
`git commit -m "feat: implement distance fog and environment gradients"`

---

### Task 4: Final Integration & Verification
**Files:**
- Modify: `src/raycaster/core.clj`

- [ ] **Step 1: Run the game**
Verify that textures appear, shading is visible on corners, and fog blends correctly.

- [ ] **Step 2: Verify performance**
Ensure there is no noticeable lag when rotating or moving.

- [ ] **Step 3: Commit**
`git commit -m "perf: finalize visual fidelity upgrades"`
