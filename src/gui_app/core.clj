(ns gui-app.core
  (:import [javax.swing JFrame JLabel JButton JPanel SwingConstants]
           [java.awt Event]))

(defn create-gui []
  (let [frame (JFrame. "Clojure Hello GUI")
        panel (JPanel.)
        label (JLabel. "Hello from Clojure!")
        button (JButton. "Click Me!")]
    
    (.setLayout panel (.getLayout (JPanel.)))
    (.add panel label)
    (.add panel button)
    
    (.add frame panel)
    (.setSize frame 300 200)
    (.setLocationRelativeTo frame nil)
    (.setDefaultCloseOperation frame JFrame/EXIT_ON_CLOSE)
    
    (.addActionListener button 
      (reify java.awt.event.ActionListener
        (actionPerformed [_ e]
          (.setText label "Button Clicked!"))))
    
    (.setVisible frame true)))

(defn -main [& args]
  (javax.swing.SwingUtilities/invokeLater
    (fn []
      (create-gui))))
