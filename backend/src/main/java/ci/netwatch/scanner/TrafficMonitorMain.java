package ci.netwatch.scanner;

/** Point d'entrée de l'expérience console de mesure du débit local. */
public class TrafficMonitorMain {

    public static void main(String[] args) {
        try {
            NetworkInfo network = new LocalNetworkDetector().detect();
            new TrafficMonitor().monitor(network);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Mesure du débit arrêtée.");
        } catch (Exception e) {
            System.err.println("Erreur de mesure : " + e.getMessage());
            System.exit(1);
        }
    }
}
