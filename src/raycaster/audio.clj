(ns raycaster.audio
  (:import [javax.sound.sampled AudioFormat AudioSystem SourceDataLine]))

(defn play-sound [sound-type]
  (future
    (try
      (let [sample-rate 8000
            format (AudioFormat. sample-rate 8 1 true true)
            line (AudioSystem/getSourceDataLine format)]
        (.open line)
        (.start line)
        (let [num-samples (case sound-type
                            :pistol (int (* sample-rate 0.15))
                            :shotgun (int (* sample-rate 0.35))
                            :pickup-medkit (int (* sample-rate 0.3))
                            :pickup-shotgun (int (* sample-rate 0.25))
                            :hurt (int (* sample-rate 0.15))
                            :enemy-death (int (* sample-rate 0.45))
                            :victory (int (* sample-rate 0.6))
                            :game-over (int (* sample-rate 0.8))
                            0)
              buffer (byte-array num-samples)]
          (dotimes [i num-samples]
            (let [t (/ i (double sample-rate))
                  val (case sound-type
                        :pistol
                        (let [env (max 0.0 (- 1.0 (/ t 0.15)))
                              freq (+ 150 (* 800 env))
                              noise (- (rand-int 256) 128)
                              sig (if (> (Math/sin (* 2 Math/PI freq t)) 0) 127 -127)]
                          (* env (+ (* 0.4 noise) (* 0.6 sig))))
                        
                        :shotgun
                        (let [env (max 0.0 (- 1.0 (/ t 0.35)))
                              noise (- (rand-int 256) 128)]
                          (* env noise 1.2))
                        
                        :pickup-medkit
                        (let [env (max 0.0 (- 1.0 (/ t 0.3)))
                              note-idx (int (/ t 0.1))
                              freq (case note-idx 0 523.25 1 659.25 2 783.99 783.99)
                              sig (Math/sin (* 2 Math/PI freq t))]
                          (* env 100 sig))
                        
                        :pickup-shotgun
                        (let [env (max 0.0 (- 1.0 (/ t 0.25)))
                              click (if (or (< t 0.06) (and (> t 0.12) (< t 0.18))) 1.0 0.0)
                              noise (- (rand-int 256) 128)]
                          (* env click noise 0.9))
                        
                        :hurt
                        (let [env (max 0.0 (- 1.0 (/ t 0.15)))
                              freq 100
                              sig (if (> (Math/sin (* 2 Math/PI freq t)) 0) 127 -127)]
                          (* env sig 0.8))
                        
                        :enemy-death
                        (let [env (max 0.0 (- 1.0 (/ t 0.45)))
                              noise (- (rand-int 256) 128)
                              freq (+ 60 (* 100 env))
                              sig (if (> (Math/sin (* 2 Math/PI freq t)) 0) 127 -127)]
                          (* env (+ (* 0.8 noise) (* 0.2 sig))))

                        :victory
                        (let [note-idx (int (/ t 0.15))
                              freq (case note-idx 0 523.25 1 659.25 2 783.99 3 1046.50 1046.50)
                              sig (Math/sin (* 2 Math/PI freq t))]
                          (* 90 sig))

                        :game-over
                        (let [env (max 0.0 (- 1.0 (/ t 0.8)))
                              freq (- 200 (* 150 t))
                              sig (if (> (Math/sin (* 2 Math/PI freq t)) 0) 127 -127)]
                          (* env sig 0.8))
                        
                        0)]
              (aset buffer i (byte (int (max -128 (min 127 val)))))))
          (.write line buffer 0 num-samples)
          (.drain line)
          (.close line)))
      (catch Exception ex
        (println "Audio playback error:" (.getMessage ex))))))
