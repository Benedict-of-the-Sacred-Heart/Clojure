(ns game.core
  (:import [javax.swing JFrame JLabel JButton JPanel]
           [java.awt Event Point Dimension Color]
           [java.util Random]))

(defn- random-pos [width height]
  (let [rnd (Random.)]
    (Point. (+ 20 (.nextInt rnd (- width 60)))
            (+ 20 (.nextInt rnd (- height 60))))))

(defn- clear-panel [panel]
  (.removeAll panel)
  (.revalidate panel)
  (.repaint panel))

(defn create-app []
  (let [frame (JFrame. "Clojure Click Game")
        main-panel (JPanel.)]
    
    (letfn [
      (show-menu []
        (clear-panel main-panel)
        (.setLayout main-panel (.getLayout (JPanel.)))
        (let [title-label (JLabel. "CLOJURE CLICK GAME")
              start-button (JButton. "Start Game")]
          (.setFont title-label (java.awt.Font. "Arial" java.awt.Font/BOLD 24))
          (.add main-panel title-label)
          (.add main-panel start-button)
          (.addActionListener start-button 
            (reify java.awt.event.ActionListener
              (actionPerformed [_ e]
                (show-game))))))
      
      (show-game []
        (clear-panel main-panel)
        (.setLayout main-panel nil)
        (let [score-label (JLabel. "Score: 0")
              target (JButton. "HIT ME!")
              back-button (JButton. "Menu")
              score (atom 0)]
          (.add main-panel score-label)
          (.setBounds score-label 10 10 100 30)
          (.add main-panel target)
          (.setBounds target 100 100 80 30)
          (.add main-panel back-button)
          (.setBounds back-button 10 440 80 30)
          
          (.addActionListener target 
            (reify java.awt.event.ActionListener
              (actionPerformed [_ e]
                (swap! score inc)
                (.setText score-label (str "Score: " @score))
                (let [pos (random-pos (.getWidth main-panel) (.getHeight main-panel))]
                  (.setBounds target (.x pos) (.y pos) 80 30)))))
          
          (.addActionListener back-button
            (reify java.awt.event.ActionListener
              (actionPerformed [_ e]
                (show-menu))))))]
    
      (.add frame main-panel)
      (.setSize frame 500 500)
      (.setLocationRelativeTo frame nil)
      (.setDefaultCloseOperation frame JFrame/EXIT_ON_CLOSE)
      (show-menu)
      (.setVisible frame true))))

(defn -main [& args]
  (javax.swing.SwingUtilities/invokeLater
    (fn []
      (create-app))))
