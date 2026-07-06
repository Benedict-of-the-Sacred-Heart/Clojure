(import java.awt.Graphics
(import javax.swing.JPanel)
(defn run [] (let [p (proxy [JPanel] (paintComponent [g] (println "hit")))] (println "Success")))
(run))