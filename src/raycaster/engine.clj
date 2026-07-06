(ns raycaster.engine)

(def levels
  [{:map [[1 1 1 1 1 1 1 1 1 1 1 1]
          [1 0 0 0 0 0 0 0 0 0 0 1]
          [1 0 1 0 0 0 0 0 0 1 0 1]
          [1 0 0 0 0 5 0 0 0 0 0 1]
          [1 0 0 0 1 1 1 1 0 0 0 1]
          [1 0 0 0 1 1 1 1 0 0 0 1]
          [1 0 0 0 0 0 6 0 0 0 0 1]
          [1 0 1 0 0 0 0 0 0 1 0 1]
          [1 0 0 0 0 0 0 0 0 0 0 1]
          [1 1 1 1 1 1 1 1 1 1 1 1]]
    :player [1.5 1.5]
    :enemies [[8.5 2.5] [2.5 7.5] [9.5 8.5]]}
   {:map [[1 1 1 1 1 1 1 1 1 1 1 1]
          [1 0 0 0 0 0 0 0 0 0 0 1]
          [1 0 1 0 1 0 1 0 1 0 0 1]
          [1 0 0 0 0 0 0 0 0 0 0 1]
          [1 0 1 0 1 0 1 0 1 0 0 1]
          [1 0 0 0 0 0 0 0 0 5 0 1]
          [1 0 1 0 1 0 1 0 1 0 0 1]
          [1 0 0 0 5 0 0 0 0 0 0 1]
          [1 0 0 0 0 0 0 0 0 6 0 1]
          [1 1 1 1 1 1 1 1 1 1 1 1]]
    :player [1.5 1.5]
    :enemies [[10.5 1.5] [10.5 8.5] [5.5 5.5] [2.5 8.5]]}])

(defn- get-tile [px py world]
  (let [tx (int px) ty (int py)
        m (:map world)]
    (if (and (>= tx 0) (< tx 12) (>= ty 0) (< ty 10))
      (nth (nth m ty) tx)
      1)))

(defn can-move? [px py world]
  (not= 1 (get-tile px py world)))

(defn cast-ray [px py angle world]
  (let [cos-a (Math/cos angle) sin-a (Math/sin angle)]
    (loop [dist 0.0]
      (let [tx (+ px (* dist cos-a)) ty (+ py (* dist sin-a))]
        (let [tile (get-tile tx ty world)]
          (if (not= 0 tile)
            (let [dx (abs (- (int tx) (int px)))
                  dy (abs (- (int ty) (int py)))
                  side (if (> dx dy) 1 0)]
              [dist tile side])
            (recur (+ dist 0.05))))))))
