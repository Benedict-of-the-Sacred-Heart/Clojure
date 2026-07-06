(ns game3d.core
  (:import [javax.swing JFrame JLabel ImageIcon]
           [java.awt Graphics Graphics2D Color BasicStroke]
           [java.awt.image BufferedImage]))

(defn- rotate-x [point angle]
  (let [y (second point) z (nth point 2) cos-a (Math/cos angle) sin-a (Math/sin angle)]
    [(first point) (- (* y cos-a) (* z sin-a)) (+ (* y sin-a) (* z cos-a))]))

(defn- rotate-y [point angle]
  (let [x (first point) z (nth point 2) cos-a (Math/cos angle) sin-a (Math/sin angle)]
    [(- (* x cos-a) (* z sin-a)) (second point) (+ (* x sin-a) (* z cos-a))]))

(defn- rotate-z [point angle]
  (let [x (first point) y (second point) cos-a (Math/cos angle) sin-a (Math/sin angle)]
    [(- (* x cos-a) (* y sin-a)) (+ (* x sin-a) (* y cos-a)) (nth point 2)]))

(defn- project [point width height]
  (let [x (first point) y (second point) z (nth point 2) fov 400 distance 4 factor (/ fov (- distance z))]
    [(+ (/ width 2) (* x factor)) (- (/ height 2) (* y factor))]))

(defn- render-cube [g2d w h vertices edges angle-x angle-y angle-z]
  (.setColor g2d Color/BLACK)
  (.fillRect g2d 0 0 w h)
  (.setColor g2d Color/GREEN)
  (.setStroke g2d (BasicStroke. 2))
  (let [rotated-vertices 
        (map (fn [v] (-> v (rotate-x angle-x) (rotate-y angle-y) (rotate-z angle-z))) vertices)]
    (doseq [edge edges]
      (let [[v1-idx v2-idx] edge
            [x1 y1] (project (nth rotated-vertices v1-idx) w h)
            [x2 y2] (project (nth rotated-vertices v2-idx) w h)]
        (.drawLine g2d (int x1) (int y1) (int x2) (int y2))))))

(defn create-app []
  (let [frame (JFrame. "Clojure 3D Cube")
        canvas (JLabel.)
        img (BufferedImage. 600 600 BufferedImage/TYPE_INT_RGB)
        g2d (.createGraphics img)
        vertices [ [1 1 1] [1 1 -1] [1 -1 1] [1 -1 -1]
                   [-1 1 1] [-1 1 -1] [-1 -1 1] [-1 -1 -1] ]
        edges [ [0 1] [0 2] [0 4] [1 3] [1 5] [2 3] [2 6] [3 7] [4 5] [4 6] [5 7] [6 7] ]
        angle-x (atom 0.0) angle-y (atom 0.0) angle-z (atom 0.0)]
    
    (.setIcon canvas (ImageIcon. img))
    (.add frame canvas)
    
    (let [timer (javax.swing.Timer. 16 
                  (reify java.awt.event.ActionListener
                    (actionPerformed [_ e]
                      (swap! angle-x + 0.01)
                      (swap! angle-y + 0.01)
                      (swap! angle-z + 0.01)
                      (render-cube g2d 600 600 vertices edges @angle-x @angle-y @angle-z)
                      (.repaint canvas))))]
      (.start timer))
    
    (.setSize frame 600 600)
    (.setLocationRelativeTo frame nil)
    (.setDefaultCloseOperation frame JFrame/EXIT_ON_CLOSE)
    (.setVisible frame true)))

(defn -main [& args]
  (javax.swing.SwingUtilities/invokeLater (fn [] (create-app))))
