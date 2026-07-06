(ns raycaster.render
  (:import [javax.swing JFrame JPanel]
           [java.awt Graphics Graphics2D Color]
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
                     :gem (generate-noise-map Color/CYAN)}))

(defn blend-color [c1 c2 factor]
  (let [f (float (max 0.0 (min 1.0 factor)))]
    (Color. (clamp (+ (.getRed c1) (int (* (- (.getRed c2) (.getRed c1)) f))))
            (clamp (+ (.getGreen c1) (int (* (- (.getGreen c2) (.getGreen c1)) f))))
            (clamp (+ (.getBlue c1) (int (* (- (.getBlue c2) (.getBlue c1)) f)))))))

(defn render-map [g2d px py ex ey world state]
  (.setColor g2d Color/DARK_GRAY)
  (let [m (:map world)]
    (dotimes [y 10]
      (dotimes [x 12]
        (let [tile (nth (nth m y) x)]
          (cond 
            (= tile 1) (.fillRect g2d (* x 8) (* y 8) 7 7)
            (= tile 2) (do (.setColor g2d Color/YELLOW) (.fillRect g2d (* x 8) (* y 8) 7 7) (.setColor g2d Color/DARK_GRAY))
            :else (.drawRect g2d (* x 8) (* y 8) 7 7)))))
  (when (not= :lost state)
    (.setColor g2d Color/RED)
    (.fillOval g2d (- (* ex 8) 2) (- (* ey 8) 2) 4 4))
  (.setColor g2d Color/BLUE)
  (.fillOval g2d (- (* px 8) 2) (- (* py 8) 2) 4 4))

(defn render-view [g2d w h px py angle ex ey world state]
  (.setColor g2d (Color. 100 100 100))
  (.fillRect g2d 0 0 w (/ h 2))
  (.setColor g2d (Color. 50 50 50))
  (.fillRect g2d 0 (/ h 2) w (- h (/ h 2)))
  (let [num-rays w]
    (dotimes [i num-rays]
      (let [ray-angle (+ angle (- (/ i num-rays) 0.5) (* Math/PI 0.5))
            [raw-dist tile side] (engine/cast-ray px py ray-angle world)
            dist (* raw-dist (Math/cos (- ray-angle (+ angle (* Math/PI 0.5)))))
            wall-height (/ 500 dist)
            hit-x (+ px (* raw-dist (Math/cos ray-angle)))
            sampled-color (get (get @textures (case tile 1 :wall 2 :goal 3 :gem))
                               (mod (int (* hit-x 10)) 64))
            base-color (if (= side 1)
                        (Color. (int (* (.getRed sampled-color) 0.8))
                                (int (* (.getGreen sampled-color) 0.8))
                                (int (* (.getBlue sampled-color) 0.8)))
                        sampled-color)
            fog-factor (min 1.0 (/ dist 12.0))
            color (blend-color base-color Color/BLACK fog-factor)]
        (.setColor g2d color)
        (.drawLine g2d i (- (/ h 2) (/ wall-height 2)) 
                i (+ (/ h 2) (/ wall-height 2))))))
  (render-map g2d px py ex ey world state))
