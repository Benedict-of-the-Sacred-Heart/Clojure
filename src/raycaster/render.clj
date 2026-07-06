(ns raycaster.render
  (:import [javax.swing JFrame JPanel]
           [java.awt Graphics Graphics2D Color BasicStroke]
           [java.util Random])
  (:require [raycaster.engine :as engine]))

(defn- clamp [val]
  (max 0 (min 255 (int val))))

(defn generate-noise-map [base-color]
  (vec (for [_ (range 64)]
         (let [r (.getRed base-color)
               g (.getGreen base-color)
               b (.getBlue base-color)
               offset (rand-int 40)]
           (Color. (clamp (+ r offset)) (clamp (+ g offset)) (clamp (+ b offset)))))))

(def textures (atom {:wall (generate-noise-map (Color. 100 100 100))
                     :goal (generate-noise-map Color/YELLOW)
                     :gem (generate-noise-map Color/CYAN)
                     :lamp (generate-noise-map (Color. 255 240 180))
                     :medkit (generate-noise-map (Color. 220 20 20))
                     :shotgun (generate-noise-map (Color. 150 150 150))}))

(defn blend-color [c1 c2 factor]
  (let [f (float (max 0.0 (min 1.0 factor)))]
    (Color. (clamp (+ (.getRed c1) (int (* (- (.getRed c2) (.getRed c1)) f))))
            (clamp (+ (.getGreen c1) (int (* (- (.getGreen c2) (.getGreen c1)) f))))
            (clamp (+ (.getBlue c1) (int (* (- (.getBlue c2) (.getBlue c1)) f)))))))

(defn- normalize-angle [a]
  (let [two-pi (* 2 Math/PI)
        rem (mod a two-pi)]
    (cond
      (> rem Math/PI) (- rem two-pi)
      (< rem (- Math/PI)) (+ rem two-pi)
      :else rem)))

(defn- find-lamps [world-map]
  (let [h (count world-map)
        w (count (first world-map))]
    (doall (for [y (range h)
                 x (range w)
                 :when (= 4 (nth (nth world-map y) x))]
             [(+ x 0.5) (+ y 0.5)]))))

(defn render-map [g2d px py world state]
  (.setColor g2d Color/DARK_GRAY)
  (let [m (:map world)]
    (dotimes [y 10]
      (dotimes [x 12]
        (let [tile (nth (nth m y) x)]
          (cond 
            (= tile 1) (.fillRect g2d (* x 8) (* y 8) 7 7)
            (= tile 2) (do (.setColor g2d Color/YELLOW) (.fillRect g2d (* x 8) (* y 8) 7 7) (.setColor g2d Color/DARK_GRAY))
            (= tile 3) (do (.setColor g2d Color/CYAN) (.fillRect g2d (* x 8) (* y 8) 7 7) (.setColor g2d Color/DARK_GRAY))
            (= tile 5) (do (.setColor g2d (Color. 220 20 20)) (.fillRect g2d (* x 8) (* y 8) 7 7) (.setColor g2d Color/DARK_GRAY))
            (= tile 6) (do (.setColor g2d (Color. 150 150 150)) (.fillRect g2d (* x 8) (* y 8) 7 7) (.setColor g2d Color/DARK_GRAY))
            :else (.drawRect g2d (* x 8) (* y 8) 7 7))))))
  ;; Draw all alive enemies
  (.setColor g2d Color/RED)
  (doseq [e (:enemies world)]
    (when (:alive e)
      (.fillOval g2d (- (* (:x e) 8) 2) (- (* (:y e) 8) 2) 4 4)))
  (.setColor g2d Color/BLUE)
  (.fillOval g2d (- (* px 8) 2) (- (* py 8) 2) 4 4))

(defn render-view [g2d w h px py angle world state]
  (let [half-h (int (/ h 2))]
    (dotimes [y half-h]
      (let [factor (- 1.0 (/ y (float half-h)))
            c (int (* 100 factor))]
        (.setColor g2d (Color. c c c))
        (.drawLine g2d 0 y w y)))
    (dotimes [y (- h half-h)]
      (let [factor (/ y (float (- h half-h)))
            c (int (* 80 factor))]
        (.setColor g2d (Color. c c c))
        (.drawLine g2d 0 (+ half-h y) w (+ half-h y)))))
  (let [lamps (find-lamps (:map world))
        z-buffer (double-array w)
        num-rays w]
    (dotimes [i num-rays]
      (let [ray-angle (+ angle (- (/ i num-rays) 0.5))
            [raw-dist tile side] (engine/cast-ray px py ray-angle world)
            dist (* raw-dist (Math/cos (- ray-angle angle)))
            wall-height (/ 500 dist)
            hit-x (+ px (* raw-dist (Math/cos ray-angle)))
            hit-y (+ py (* raw-dist (Math/sin ray-angle)))
            sampled-color (get (get @textures (case tile 1 :wall 2 :goal 3 :gem 4 :lamp 5 :medkit 6 :shotgun))
                               (mod (int (* hit-x 10)) 64))
            base-color (if (= side 1)
                        (Color. (int (* (.getRed sampled-color) 0.8))
                                (int (* (.getGreen sampled-color) 0.8))
                                (int (* (.getBlue sampled-color) 0.8)))
                        sampled-color)
            lamp-boost (if (empty? lamps)
                         0.0
                         (let [min-dist (apply min (map (fn [[lx ly]]
                                                          (let [dx (- hit-x lx)
                                                                dy (- hit-y ly)]
                            (Math/sqrt (+ (* dx dx) (* dy dy)))))
                                                        lamps))]
                           (max 0.0 (- 1.0 (/ min-dist 3.0)))))
            boosted-color (if (= tile 4)
                            base-color
                            (let [r (clamp (* (.getRed base-color) (+ 1.0 (* lamp-boost 0.8))))
                                  g (clamp (* (.getGreen base-color) (+ 1.0 (* lamp-boost 0.8))))
                                  b (clamp (* (.getBlue base-color) (+ 1.0 (* lamp-boost 0.8))))]
                              (Color. r g b)))
            fog-factor (if (= tile 4) 0.0 (min 1.0 (/ dist 12.0)))
            color (blend-color boosted-color Color/BLACK fog-factor)]
        (aset z-buffer i dist)
        (.setColor g2d color)
        (.drawLine g2d i (- (/ h 2) (/ wall-height 2)) 
                i (+ (/ h 2) (/ wall-height 2)))))
    
    ;; Sprite rendering (All Alive Enemies sorted by distance descending)
    (let [enemies (:enemies world)
          sorted-enemies (sort-by :dist >
                                  (for [e enemies
                                        :when (:alive e)
                                        :let [dx (- (:x e) px)
                                              dy (- (:y e) py)
                                              dist (Math/sqrt (+ (* dx dx) (* dy dy)))]]
                                    (assoc e :dist dist :dx dx :dy dy)))]
      (doseq [e sorted-enemies]
        (let [dist-to-enemy (:dist e)
              dx (:dx e)
              dy (:dy e)]
          (when (> dist-to-enemy 0.2)
            (let [angle-to-enemy (Math/atan2 dy dx)
                  diff (normalize-angle (- angle-to-enemy angle))]
              (when (and (> diff -0.5) (< diff 0.5))
                (let [screen-x (int (* w (+ 0.5 (/ diff 1.0))))
                      sprite-height (int (/ 400 dist-to-enemy))
                      sprite-width sprite-height
                      draw-x-start (- screen-x (/ sprite-width 2))
                      draw-y-start (- (/ h 2) (/ sprite-height 2))]
                  (when (> (:shooting e 0) 0)
                    (.setColor g2d (Color. 255 0 0 220))
                    (.setStroke g2d (BasicStroke. 3.0))
                    (.drawLine g2d screen-x (+ draw-y-start (int (/ sprite-height 2)))
                               (int (/ w 2)) h)
                    (.setStroke g2d (BasicStroke. 1.0)))
                  (dotimes [col-idx sprite-width]
                    (let [col (+ draw-x-start col-idx)]
                      (when (and (>= col 0) (< col w))
                        (when (< dist-to-enemy (aget z-buffer col))
                          (let [edge-val (/ (- col screen-x) (float (/ sprite-width 2)))
                                abs-edge (Math/abs edge-val)]
                            (when (< abs-edge 0.9)
                              (let [col-height sprite-height
                                    fog-factor (min 1.0 (/ dist-to-enemy 12.0))
                                    top-y (int draw-y-start)
                                    eye-start-y (+ top-y (int (* col-height 0.4)))
                                    eye-height (int (* col-height 0.15))
                                    bottom-body-y (+ eye-start-y eye-height)
                                    bottom-body-height (int (* col-height 0.25))
                                    flame-y (+ bottom-body-y bottom-body-height)
                                    flame-height (int (* col-height 0.2))
                                    
                                    chassis-color (Color. 120 120 130)
                                    border-color (Color. 60 60 70)
                                    eye-color (Color. 255 0 0)
                                    flame-color (if (< (rand) 0.5) (Color. 255 140 0) (Color. 255 200 0))]
                                
                                ;; Draw top chassis
                                (let [h1 (int (* col-height 0.4))
                                      c1 (blend-color (if (> abs-edge 0.7) border-color chassis-color) Color/BLACK fog-factor)]
                                  (.setColor g2d c1)
                                  (.drawLine g2d col top-y col (+ top-y h1)))
                                
                                ;; Draw eye / visor
                                (let [c2 (blend-color (if (and (< abs-edge 0.45) (> eye-height 0)) eye-color (if (> abs-edge 0.7) border-color chassis-color)) Color/BLACK fog-factor)]
                                  (.setColor g2d c2)
                                  (.drawLine g2d col eye-start-y col (+ eye-start-y eye-height)))
                                
                                ;; Draw bottom chassis
                                (let [c3 (blend-color (if (> abs-edge 0.7) border-color chassis-color) Color/BLACK fog-factor)]
                                  (.setColor g2d c3)
                                  (.drawLine g2d col bottom-body-y col (+ bottom-body-y bottom-body-height)))
                                
                                ;; Draw thruster flame
                                (when (and (< abs-edge 0.3) (> flame-height 0))
                                  (let [c4 (blend-color flame-color Color/BLACK fog-factor)]
                                    (.setColor g2d c4)
                                    (.drawLine g2d col flame-y col (+ flame-y flame-height))))))))))))))))))
  (render-map g2d px py world state)))
