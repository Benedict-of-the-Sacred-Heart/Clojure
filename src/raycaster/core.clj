(ns raycaster.core
  (:import [javax.swing JFrame JPanel]
           [java.awt Graphics Graphics2D Color Font])
  (:require [raycaster.engine :as eng]
            [raycaster.render :as rend]
            [raycaster.audio :as audio]))

(defn- get-initial-state [level-idx]
  (let [level (nth eng/levels level-idx)]
    {:level-idx level-idx
     :map (:map level)
     :hp 100
     :max-hp 100
     :player {:x (first (:player level))
              :y (second (:player level))
              :angle 0.0}
     :enemies (mapv (fn [[ex ey]] {:x ex :y ey :alive true :hp 2 :shooting 0}) (:enemies level))
     :weapon :pistol
     :weapon-inventory #{:pistol}
     :attack-cooldown 0
     :muzzle-flash 0
     :status :title
     :difficulty :normal
     :start-time (System/currentTimeMillis)
     :last-hit-time 0
     :weapon-pickup-time 0
     :shots-fired 0
     :shots-hit 0
     :drones-destroyed 0}))

(defn- update-player [state keys]
  (let [p (:player state)
        cos-a (Math/cos (:angle p))
        sin-a (Math/sin (:angle p))
        move-speed 0.05
        rot-speed 0.05
        new-angle (cond 
                    (contains? keys java.awt.event.KeyEvent/VK_A) (- (:angle p) rot-speed)
                    (contains? keys java.awt.event.KeyEvent/VK_D) (+ (:angle p) rot-speed)
                    :else (:angle p))]
    (let [nx (if (contains? keys java.awt.event.KeyEvent/VK_W) (+ (:x p) (* move-speed cos-a)) (:x p))
          ny (if (contains? keys java.awt.event.KeyEvent/VK_W) (+ (:y p) (* move-speed sin-a)) (:y p))
          sx (if (contains? keys java.awt.event.KeyEvent/VK_S) (- (:x p) (* move-speed cos-a)) (:x p))
          sy (if (contains? keys java.awt.event.KeyEvent/VK_S) (- (:y p) (* move-speed sin-a)) (:y p))]
      (let [final-x (if (and (contains? keys java.awt.event.KeyEvent/VK_W) (eng/can-move? nx ny state)) nx
                      (if (and (contains? keys java.awt.event.KeyEvent/VK_S) (eng/can-move? sx sy state)) sx (:x p)))
            final-y (if (and (contains? keys java.awt.event.KeyEvent/VK_W) (eng/can-move? nx ny state)) ny
                      (if (and (contains? keys java.awt.event.KeyEvent/VK_S) (eng/can-move? sx sy state)) sy (:y p)))]
        (-> state
            (assoc-in [:player :x] final-x)
            (assoc-in [:player :y] final-y)
            (assoc-in [:player :angle] new-angle))))))

(defn- update-enemies [state]
  (if (= (:status state) :playing)
    (let [p (:player state)
          px (:x p) py (:y p)
          diff-factor (if (= (:difficulty state) :hard) 1.6 1.0)
          
          ;; First, move enemies and decrement their shooting flash
          moved-enemies (mapv (fn [e]
                                (if (:alive e)
                                  (let [dx (- px (:x e))
                                        dy (- py (:y e))
                                        dist (Math/sqrt (+ (* dx dx) (* dy dy)))
                                        dec-shoot (if (> (:shooting e 0) 0) (dec (:shooting e)) 0)]
                                    (if (> dist 0.2)
                                      (let [ux (/ dx dist) uy (/ dy dist)
                                            speed (* 0.015 diff-factor)
                                            nx (+ (:x e) (* speed ux)) ny (+ (:y e) (* speed uy))
                                            can-x (eng/can-move? nx (:y e) state)
                                            can-y (eng/can-move? (:x e) ny state)
                                            new-pos-e (cond
                                                        (and can-x can-y) (assoc e :x nx :y ny)
                                                        can-x (assoc e :x nx)
                                                        can-y (assoc e :y ny)
                                                        :else e)]
                                        (assoc new-pos-e :shooting dec-shoot))
                                      (assoc e :shooting dec-shoot)))
                                  e))
                              (:enemies state))
          
          ;; Second, check drone attack chance
          shot-data (map (fn [e]
                           (if (:alive e)
                             (let [dx (- px (:x e))
                                   dy (- py (:y e))
                                   dist (Math/sqrt (+ (* dx dx) (* dy dy)))]
                               (if (and (< dist 5.0) (< (rand) 0.015))
                                 [(assoc e :shooting 5) (if (= (:difficulty state) :hard) 20 10)]
                                 [e 0]))
                             [e 0]))
                         moved-enemies)
          
          final-enemies (mapv first shot-data)
          dmg (reduce + 0 (map second shot-data))
          
          new-hp (max 0 (- (:hp state) dmg))
          status (if (<= new-hp 0) :game-over (:status state))
          last-hit-time (if (> dmg 0) (System/currentTimeMillis) (:last-hit-time state))]
      (-> state
          (assoc :enemies final-enemies :hp new-hp :status status)
          (cond-> (> dmg 0) (assoc :last-hit-time last-hit-time))))
    state))

(defn- check-collisions [state]
  (let [p (:player state)
        tile (nth (nth (:map state) (int (:y p))) (int (:x p)))
        all-dead? (every? (fn [e] (not (:alive e))) (:enemies state))]
    (cond 
      all-dead?
      (assoc state :status :intermission)
      
      (= tile 5)
      (let [new-map (assoc-in (:map state) [(int (:y p)) (int (:x p))] 0)]
        (-> state
            (assoc :map new-map)
            (assoc :hp (min 100 (+ (:hp state) 30)))))

      (= tile 6)
      (let [new-map (assoc-in (:map state) [(int (:y p)) (int (:x p))] 0)]
        (-> state
            (assoc :map new-map)
            (update :weapon-inventory conj :shotgun)
            (assoc :weapon :shotgun)
            (assoc :weapon-pickup-time (System/currentTimeMillis))))

      :else state)))

(defn update-game [state keys]
  (-> state
     (update-player keys)
     (update-enemies)
     (check-collisions)))

(defn- targeted-enemy-idx [state]
  (let [p (:player state)
        enemies (:enemies state)
        px (:x p) py (:y p)
        targeted (for [[idx e] (map-indexed vector enemies)
                       :when (:alive e)
                       :let [dx (- (:x e) px)
                             dy (- (:y e) py)
                             dist (Math/sqrt (+ (* dx dx) (* dy dy)))
                             angle-to-enemy (Math/atan2 dy dx)
                             diff (Math/abs (- angle-to-enemy (:angle p)))
                             normalized-diff (if (> diff Math/PI) (- (* 2 Math/PI) diff) diff)]
                       :when (and (< dist 7.0) 
                                  (< normalized-diff (if (= (:weapon state) :shotgun) 0.35 0.15)))]
                   {:idx idx, :dist dist})]
    (if (empty? targeted)
      nil
      (:idx (first (sort-by :dist targeted))))))

(defn- draw-player-weapon [g2d w h flash-count cooldown weapon]
  (let [recoil (if (> flash-count 0) (* flash-count 6) 0)
        center-x (int (/ w 2))
        bottom-y h]
    (if (= weapon :pistol)
      (do
        ;; Gun Body / Slide (Metallic gray)
        (.setColor g2d (Color. 70 70 80))
        (.fillRect g2d (- center-x 15) (+ (- bottom-y 120) recoil) 30 120)
        ;; Sight highlight
        (.setColor g2d (Color. 120 120 130))
        (.fillRect g2d (- center-x 2) (+ (- bottom-y 120) recoil) 4 120)
        ;; Barrel opening (black circle)
        (.setColor g2d Color/BLACK)
        (.fillOval g2d (- center-x 6) (+ (- bottom-y 118) recoil) 12 12)
        ;; Muzzle flash
        (when (> flash-count 0)
          (.setColor g2d (Color. 255 200 0))
          (.fillOval g2d (- center-x 25) (+ (- bottom-y 145) recoil) 50 50)
          (.setColor g2d (Color. 255 100 0))
          (.fillOval g2d (- center-x 15) (+ (- bottom-y 135) recoil) 30 30)
          (.setColor g2d Color/WHITE)
          (.fillOval g2d (- center-x 8) (+ (- bottom-y 128) recoil) 16 16)))
      
      (do
        ;; Shotgun Barrels (Double barrel)
        (.setColor g2d (Color. 60 60 65))
        (.fillRect g2d (- center-x 22) (+ (- bottom-y 150) recoil) 20 150)
        (.fillRect g2d center-x (+ (- bottom-y 150) recoil) 20 150)
        
        ;; Dark barrel openings
        (.setColor g2d Color/BLACK)
        (.fillOval g2d (- center-x 18) (+ (- bottom-y 148) recoil) 12 12)
        (.fillOval g2d (+ center-x 4) (+ (- bottom-y 148) recoil) 12 12)
        
        ;; Wooden foregrip
        (.setColor g2d (Color. 110 60 30))
        (.fillRect g2d (- center-x 28) (+ (- bottom-y 60) (int (/ recoil 2))) 56 60)
        (.setColor g2d (Color. 90 45 20))
        (.fillRect g2d (- center-x 28) (+ (- bottom-y 60) (int (/ recoil 2))) 6 60)
        (.fillRect g2d (+ center-x 22) (+ (- bottom-y 60) (int (/ recoil 2))) 6 60)
        
        ;; Massive muzzle flash + smoke
        (when (> flash-count 0)
          ;; Smoke puff
          (.setColor g2d (Color. 200 200 200 120))
          (.fillOval g2d (- center-x 35) (+ (- bottom-y 200) (* flash-count 4)) 30 30)
          (.fillOval g2d (+ center-x 5) (+ (- bottom-y 210) (* flash-count 5)) 25 25)
          
          ;; Flame
          (.setColor g2d (Color. 255 180 0))
          (.fillOval g2d (- center-x 40) (+ (- bottom-y 190) recoil) 80 80)
          (.setColor g2d (Color. 255 80 0))
          (.fillOval g2d (- center-x 25) (+ (- bottom-y 175) recoil) 50 50)
          (.setColor g2d Color/WHITE)
          (.fillOval g2d (- center-x 12) (+ (- bottom-y 162) recoil) 24 24))))))

(defn- draw-hud-portrait [g2d cx cy hp weapon-pickup-time keys]
  (let [dead? (<= hp 0)
        recent-pickup? (< (- (System/currentTimeMillis) weapon-pickup-time) 1500)
        look-dir (cond
                   (contains? keys java.awt.event.KeyEvent/VK_A) :left
                   (contains? keys java.awt.event.KeyEvent/VK_D) :right
                   :else (case (mod (int (/ (System/currentTimeMillis) 1000)) 3)
                           0 :center
                           1 :left
                           2 :right
                           :center))]
    ;; Box border
    (.setColor g2d (Color. 50 50 60))
    (.fillRect g2d (- cx 25) (- cy 25) 50 50)
    (.setColor g2d (Color. 150 150 160))
    (.drawRect g2d (- cx 24) (- cy 24) 48 48)
    (.drawRect g2d (- cx 22) (- cy 22) 44 44)
    
    (if dead?
      ;; Dead face
      (do
        (.setColor g2d (Color. 180 180 180)) ; pale dead skin
        (.fillOval g2d (- cx 15) (- cy 15) 30 30)
        ;; X eyes
        (.setColor g2d Color/BLACK)
        (.drawLine g2d (- cx 8) (- cy 6) (- cx 4) (- cy 2))
        (.drawLine g2d (- cx 4) (- cy 6) (- cx 8) (- cy 2))
        (.drawLine g2d (+ cx 4) (- cy 6) (+ cx 8) (- cy 2))
        (.drawLine g2d (+ cx 8) (- cy 6) (+ cx 4) (- cy 2))
        ;; Flat mouth
        (.drawLine g2d (- cx 6) (+ cy 6) (+ cx 6) (+ cy 6)))
      
      (do
        ;; Skin
        (.setColor g2d (Color. 244 194 154))
        (.fillOval g2d (- cx 15) (- cy 15) 30 30)
        
        ;; Helmet (Green)
        (.setColor g2d (Color. 34 139 34))
        (.fillArc g2d (- cx 16) (- cy 16) 32 32 0 180)
        (.setColor g2d (Color. 0 100 0))
        (.drawArc g2d (- cx 16) (- cy 16) 32 32 0 180)
        
        ;; Eyes
        (.setColor g2d Color/WHITE)
        (.fillOval g2d (- cx 7) (- cy 4) 5 4)
        (.fillOval g2d (+ cx 2) (- cy 4) 5 4)
        
        ;; Pupils
        (.setColor g2d Color/BLACK)
        (let [pupil-offset (case look-dir
                             :left -2
                             :right 2
                             :center 0)]
          (.fillOval g2d (+ (- cx 6) pupil-offset) (- cy 3) 2 2)
          (.fillOval g2d (+ (+ cx 3) pupil-offset) (- cy 3) 2 2))
        
        ;; Mouth
        (.setColor g2d (Color. 150 50 50))
        (cond
          recent-pickup?
          ;; Wide grin
          (.fillArc g2d (- cx 6) (+ cy 1) 12 10 0 -180)
          
          (>= hp 70)
          ;; Smile
          (.drawArc g2d (- cx 6) (+ cy 2) 12 6 0 -180)
          
          (>= hp 30)
          ;; Straight face
          (.drawLine g2d (- cx 5) (+ cy 5) (+ cx 5) (+ cy 5))
          
          :else
          ;; Frown
          (.drawArc g2d (- cx 6) (+ cy 6) 12 6 0 180))
        
        ;; Blood/Damage overlay
        (when (< hp 75)
          ;; Small scratch
          (.setColor g2d (Color. 220 20 20))
          (.drawLine g2d (- cx 10) (- cy 8) (- cx 6) (- cy 10)))
        (when (< hp 50)
          ;; Bruise
          (.setColor g2d (Color. 128 0 128 150))
          (.fillOval g2d (+ cx 5) (+ cy 3) 6 6)
          (.setColor g2d (Color. 220 20 20))
          (.drawLine g2d (+ cx 2) (- cy 8) (+ cx 8) (- cy 10)))
        (when (< hp 25)
          ;; Severe blood
          (.setColor g2d (Color. 200 10 10))
          (.fillOval g2d (- cx 8) (+ cy 4) 5 5)
          (.fillOval g2d (+ cx 6) (- cy 5) 4 4))))))

(defn create-game []
  (let [state (atom (get-initial-state 0))
        keys (atom #{})
        panel (proxy [JPanel] []
                (paintComponent [g]
                  (proxy-super paintComponent g)
                  (let [g2d (cast Graphics2D g)
                        w (.getWidth this)
                        h (.getHeight this)
                        s @state
                        world s]
                    (cond
                      (= (:status s) :title)
                      (do
                        ;; Gradient background
                        (let [g-rect (java.awt.geom.Rectangle2D$Double. 0 0 w h)
                              gp (java.awt.GradientPaint. 0 0 (Color. 15 15 25) 0 h (Color. 30 20 40))]
                          (.setPaint g2d gp)
                          (.fill g2d g-rect))
                        
                        ;; Title
                        (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 40))
                        (.setColor g2d (Color. 100 100 100))
                        (.drawString g2d "ARENA SHOOTER 3D" (+ (int (/ w 2)) -188) (+ (int (/ h 3)) 2))
                        (.setColor g2d (Color. 255 215 0))
                        (.drawString g2d "ARENA SHOOTER 3D" (+ (int (/ w 2)) -190) (int (/ h 3)))
                        
                        ;; Subtitle/Controls
                        (.setFont g2d (Font. "SansSerif" java.awt.Font/PLAIN 16))
                        (.setColor g2d (Color. 180 180 180))
                        (.drawString g2d "WASD to Move | A/D to Rotate | Space to Shoot" (+ (int (/ w 2)) -190) (+ (int (/ h 2)) -20))
                        (.drawString g2d "1 / 2 to Switch Weapons | Pick up Medkits & Shotguns" (+ (int (/ w 2)) -210) (int (/ h 2)))
                        
                        ;; Difficulty Selector
                        (.drawString g2d "Select Difficulty (Press N for Normal, H for Hard):" (+ (int (/ w 2)) -200) (+ (int (/ h 2)) 40))
                        (let [diff (:difficulty s)]
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 20))
                          (.setColor g2d (if (= diff :normal) (Color. 50 205 50) Color/GRAY))
                          (.drawString g2d "NORMAL" (+ (int (/ w 2)) -70) (+ (int (/ h 2)) 70))
                          (.setColor g2d (if (= diff :hard) (Color. 220 20 20) Color/GRAY))
                          (.drawString g2d "HARD" (+ (int (/ w 2)) 20) (+ (int (/ h 2)) 70)))
                        
                        ;; Start Instruction
                        (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 22))
                        (.setColor g2d Color/WHITE)
                        (.drawString g2d "Press ENTER to Start" (+ (int (/ w 2)) -110) (+ (int (/ h 2)) 120)))

                      (= (:status s) :intermission)
                      (do
                        ;; Gradient background
                        (let [g-rect (java.awt.geom.Rectangle2D$Double. 0 0 w h)
                              gp (java.awt.GradientPaint. 0 0 (Color. 10 20 30) 0 h (Color. 20 10 25))]
                          (.setPaint g2d gp)
                          (.fill g2d g-rect))
                        
                        ;; Header
                        (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 36))
                        (.setColor g2d (Color. 255 215 0))
                        (.drawString g2d (str "LEVEL " (inc (:level-idx s)) " CLEARED") (+ (int (/ w 2)) -160) (+ (int (/ h 4)) -20))
                        
                        ;; Stats calculation
                        (let [elapsed (- (System/currentTimeMillis) (:start-time s))
                              secs (int (/ elapsed 1000))
                              drones (:drones-destroyed s)
                              total-drones (count (:enemies s))
                              accuracy (if (> (:shots-fired s) 0)
                                         (int (* 100 (/ (:shots-hit s) (float (:shots-fired s)))))
                                         0)
                              par 30
                              rank (cond
                                     (and (>= accuracy 80) (<= secs 25)) "S"
                                     (and (>= accuracy 60) (<= secs 35)) "A"
                                     (and (>= accuracy 40) (<= secs 45)) "B"
                                     (and (>= accuracy 20) (<= secs 60)) "C"
                                     :else "D")
                              rank-color (case rank
                                           "S" (Color. 255 215 0) ; gold
                                           "A" (Color. 50 205 50) ; green
                                           "B" (Color. 0 206 209) ; cyan
                                           "C" (Color. 255 165 0) ; orange
                                           (Color. 180 180 180))] ; gray
                          
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/PLAIN 20))
                          (.setColor g2d (Color. 200 200 200))
                          (.drawString g2d (str "Drones Destroyed: " drones " / " total-drones) (+ (int (/ w 2)) -120) (+ (int (/ h 2)) -40))
                          (.drawString g2d (str "Time Taken: " secs "s  (Par: " par "s)") (+ (int (/ w 2)) -120) (int (/ h 2)))
                          (.drawString g2d (str "Firing Accuracy: " accuracy "%") (+ (int (/ w 2)) -120) (+ (int (/ h 2)) 40))
                          
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 30))
                          (.setColor g2d Color/WHITE)
                          (.drawString g2d "COMBAT RANK: " (+ (int (/ w 2)) -120) (+ (int (/ h 2)) 90))
                          (.setColor g2d rank-color)
                          (.drawString g2d rank (int (+ (/ w 2) 75)) (+ (int (/ h 2)) 90)))
                        
                        ;; Continue prompt
                        (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 22))
                        (.setColor g2d Color/WHITE)
                        (.drawString g2d "Press ENTER to Continue" (+ (int (/ w 2)) -120) (+ (int (/ h 2)) 140)))

                      :else
                      (do
                        (rend/render-view g2d w h (:x (:player s)) (:y (:player s)) (:angle (:player s)) 
                                          world (:status s))
                        
                        ;; HUD bar background
                        (.setColor g2d (Color. 30 30 35))
                        (.fillRect g2d 0 (- h 60) w 60)
                        (.setColor g2d (Color. 60 60 70))
                        (.drawLine g2d 0 (- h 60) w (- h 60))
                        
                        ;; Text Stats
                        (let [elapsed (- (System/currentTimeMillis) (:start-time s))
                              secs (/ elapsed 1000)]
                          (.setColor g2d Color/WHITE)
                          (.setFont g2d (Font. "Arial" java.awt.Font/BOLD 16))
                          (.drawString g2d (str "TIME: " (int secs) "s") 20 (- h 25))
                          (.drawString g2d (str "HP: " (:hp s) "/100") 120 (- h 25))
                          (.drawString g2d (str "DRONES: " (count (filter :alive (:enemies s)))) (- w 220) (- h 25))
                          (.drawString g2d (str "WEAPON: " (.toUpperCase (name (:weapon s)))) (- w 110) (- h 25)))
                        
                        ;; Dynamic HUD Portrait
                        (draw-hud-portrait g2d (int (/ w 2)) (- h 30) (:hp s) (:weapon-pickup-time s) @keys)

                        ;; Game Over Screen Overlay
                        (when (= (:status s) :game-over)
                          (.setColor g2d (Color. 0 0 0 200))
                          (.fillRect g2d 0 0 w h)
                          (.setColor g2d (Color. 220 20 20))
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 40))
                          (.drawString g2d "GAME OVER!" (+ (int (/ w 2)) -120) (int (/ h 2)))
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/PLAIN 20))
                          (.setColor g2d Color/WHITE)
                          (.drawString g2d "Press R to Restart" (+ (int (/ w 2)) -80) (+ (int (/ h 2)) 50)))
                        
                        ;; Victory Screen Overlay
                        (when (= (:status s) :victory)
                          (.setColor g2d (Color. 0 0 0 180))
                          (.fillRect g2d 0 0 w h)
                          (.setColor g2d (Color. 255 215 0))
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/BOLD 40))
                          (.drawString g2d "VICTORY! ALL GUARDS ELIMINATED" (+ (int (/ w 2)) -320) (int (/ h 2)))
                          (.setFont g2d (Font. "SansSerif" java.awt.Font/PLAIN 20))
                          (.setColor g2d Color/WHITE)
                          (.drawString g2d "Press R to Restart" (+ (int (/ w 2)) -80) (+ (int (/ h 2)) 50)))

                        (when (= (:status s) :playing)
                          (draw-player-weapon g2d w (- h 60) (:muzzle-flash s) (:attack-cooldown s) (:weapon s))
                          
                          ;; Crosshair
                          (if (targeted-enemy-idx s)
                            (.setColor g2d Color/RED)
                            (.setColor g2d (Color. 200 200 200 150)))
                          (.drawLine g2d (- (/ w 2) 8) (/ h 2) (- (/ w 2) 2) (/ h 2))
                          (.drawLine g2d (+ (/ w 2) 2) (/ h 2) (+ (/ w 2) 8) (/ h 2))
                          (.drawLine g2d (/ w 2) (- (/ h 2) 8) (/ w 2) (- (/ h 2) 2))
                          (.drawLine g2d (/ w 2) (+ (/ h 2) 2) (/ w 2) (+ (/ h 2) 8))
                          
                          ;; Directional Damage Vignette
                          (let [hit-elapsed (- (System/currentTimeMillis) (:last-hit-time s))]
                            (when (< hit-elapsed 300)
                              (let [alpha (int (* 150 (- 1.0 (/ hit-elapsed 300.0))))]
                                (.setColor g2d (Color. 255 0 0 alpha))
                                (.fillRect g2d 0 0 w 8)
                                (.fillRect g2d 0 (- h 68) w 8)
                                (.fillRect g2d 0 0 8 (- h 60))
                                (.fillRect g2d (- w 8) 0 8 (- h 60)))))))))))
        frame (JFrame. "Clojure Arena 3D")]
    (.setBackground panel Color/BLACK)
    (.add frame panel)
    (.setSize frame 600 400)
    (.setLocationRelativeTo frame nil)
    (.setDefaultCloseOperation frame JFrame/EXIT_ON_CLOSE)
    (.addKeyListener frame 
      (proxy [java.awt.event.KeyAdapter] []
        (keyPressed [e]
          (let [k (.getKeyCode e)]
            (swap! keys conj k)
            (cond
              ;; Difficulty setting in Title
              (and (= k java.awt.event.KeyEvent/VK_N) (= (:status @state) :title))
              (swap! state assoc :difficulty :normal)

              (and (= k java.awt.event.KeyEvent/VK_H) (= (:status @state) :title))
              (swap! state assoc :difficulty :hard)

              ;; Start playing from Title
              (and (= k java.awt.event.KeyEvent/VK_ENTER) (= (:status @state) :title))
              (swap! state assoc :status :playing :start-time (System/currentTimeMillis))

              ;; Intermission transition
              (and (= k java.awt.event.KeyEvent/VK_ENTER) (= (:status @state) :intermission))
              (let [s @state
                    next-lvl (inc (:level-idx s))]
                (if (< next-lvl (count eng/levels))
                  (let [lvl (eng/levels next-lvl)]
                    (reset! state (assoc (get-initial-state next-lvl)
                                         :status :playing
                                         :difficulty (:difficulty s)
                                         :weapon (:weapon s)
                                         :weapon-inventory (:weapon-inventory s))))
                  (swap! state assoc :status :victory)))

              ;; Restart
              (and (= k java.awt.event.KeyEvent/VK_R) 
                   (or (= (:status @state) :victory) (= (:status @state) :game-over)))
              (reset! state (get-initial-state 0))

              ;; Weapon switches
              (= k java.awt.event.KeyEvent/VK_1) 
              (when (contains? (:weapon-inventory @state) :pistol) (swap! state assoc :weapon :pistol))
              
              (= k java.awt.event.KeyEvent/VK_2) 
              (when (contains? (:weapon-inventory @state) :shotgun) (swap! state assoc :weapon :shotgun))
              
              ;; Shooting
              (and (= k java.awt.event.KeyEvent/VK_SPACE) 
                   (= (:status @state) :playing) 
                   (<= (:attack-cooldown @state) 0))
              (do
                (audio/play-sound (:weapon @state))
                (swap! state update :shots-fired inc)
                (let [target-idx (targeted-enemy-idx @state)
                      dmg (if (= (:weapon @state) :shotgun) 2 1)
                      cooldown (if (= (:weapon @state) :shotgun) 30 10)]
                  (when target-idx
                    (swap! state (fn [s]
                                   (let [e (nth (:enemies s) target-idx)
                                         new-hp (- (:hp e) dmg)
                                         new-alive (> new-hp 0)
                                         updated-e (assoc e :hp new-hp :alive new-alive)]
                                     (-> s
                                         (assoc-in [:enemies target-idx] updated-e)
                                         (update :shots-hit inc)
                                         (cond-> (not new-alive) (update :drones-destroyed inc)))))))
                  (swap! state (fn [s] (assoc s :muzzle-flash 5 :attack-cooldown cooldown))))))))
        (keyReleased [e]
          (swap! keys disj (.getKeyCode e)))))
    (.setVisible frame true)
    (let [timer (javax.swing.Timer. 16 (reify java.awt.event.ActionListener
                                         (actionPerformed [_ e]
                                           (swap! state (fn [s] (if (> (:attack-cooldown s) 0) 
                                                                 (assoc s :attack-cooldown (dec (:attack-cooldown s)))
                                                                 s)))
                                           (swap! state (fn [s] (if (> (:muzzle-flash s) 0) 
                                                                 (assoc s :muzzle-flash (dec (:muzzle-flash s)))
                                                                 s)))
                                           (when (= (:status @state) :playing)
                                             (let [old-s @state]
                                               (swap! state update-game @keys)
                                               (let [new-s @state]
                                                 (cond
                                                   (= (:status new-s) :game-over)
                                                   (audio/play-sound :game-over)
                                                   
                                                   (= (:status new-s) :victory)
                                                   (audio/play-sound :victory)
                                                   
                                                   :else
                                                   (do
                                                     (when (< (:hp new-s) (:hp old-s))
                                                       (audio/play-sound :hurt))
                                                     (when (and (> (:hp new-s) (:hp old-s))
                                                                (= (:level-idx new-s) (:level-idx old-s)))
                                                       (audio/play-sound :pickup-medkit))
                                                     (when (> (count (:weapon-inventory new-s))
                                                              (count (:weapon-inventory old-s)))
                                                       (audio/play-sound :pickup-shotgun))
                                                     (let [old-alive (count (filter :alive (:enemies old-s)))
                                                           new-alive (count (filter :alive (:enemies new-s)))]
                                                       (when (< new-alive old-alive)
                                                         (audio/play-sound :enemy-death)))
                                                     (when (> (:level-idx new-s) (:level-idx old-s))
                                                       (audio/play-sound :victory)))))))
                                           (.repaint panel))))]
      (.start timer))))

(defn -main [& args]
  (javax.swing.SwingUtilities/invokeLater (fn [] (create-game))))
