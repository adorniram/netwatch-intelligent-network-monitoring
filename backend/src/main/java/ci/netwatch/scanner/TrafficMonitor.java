package ci.netwatch.scanner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Mesure le débit de la carte réseau locale avec les compteurs Windows. */
public class TrafficMonitor {

    private static final long INTERVAL_MILLIS = 1_000;
    private static final double BITS_PER_MEGABIT = 1_000_000.0;

    public void monitor(NetworkInfo network) throws Exception {
        System.out.println("Débit du PC uniquement — Ctrl+C pour arrêter.");
        System.out.println("Interface : " + network.interfaceName());
        System.out.printf("%-22s %-22s%n", "Téléchargement", "Envoi");

        Snapshot previous = readSnapshot(network.interfaceIndex());
        long previousTime = System.nanoTime();

        while (!Thread.currentThread().isInterrupted()) {
            Thread.sleep(INTERVAL_MILLIS);
            Snapshot current = readSnapshot(network.interfaceIndex());
            long currentTime = System.nanoTime();
            double elapsedSeconds = (currentTime - previousTime) / 1_000_000_000.0;

            // Les compteurs sont cumulatifs ; leur différence sur la durée donne les octets/s.
            long receivedDelta = nonNegativeDelta(current.receivedBytes(), previous.receivedBytes());
            long sentDelta = nonNegativeDelta(current.sentBytes(), previous.sentBytes());
            double downloadMbps = receivedDelta * 8.0 / elapsedSeconds / BITS_PER_MEGABIT;
            double uploadMbps = sentDelta * 8.0 / elapsedSeconds / BITS_PER_MEGABIT;

            System.out.printf(Locale.ROOT, "↓ %8.3f Mbps          ↑ %8.3f Mbps%n",
                    downloadMbps, uploadMbps);
            previous = current;
            previousTime = currentTime;
        }
    }

    /** Lit les compteurs reçus/envoyés de l'interface par l'API réseau de Windows. */
    private Snapshot readSnapshot(int interfaceIndex) throws IOException, InterruptedException {
        String script = "$ErrorActionPreference='Stop'; "
                + "$adapter=Get-NetAdapter -InterfaceIndex " + interfaceIndex + "; "
                + "$stats=Get-NetAdapterStatistics -Name $adapter.Name; "
                + "[Console]::WriteLine($stats.ReceivedBytes.ToString()+'|'+$stats.SentBytes.ToString())";
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                "-Command", script).redirectErrorStream(true).start();

        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("La lecture des compteurs réseau Windows a dépassé 5 secondes.");
        }

        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (process.exitValue() != 0) {
            throw new IOException("Impossible de lire les compteurs de l'interface réseau : " + output);
        }

        String[] values = output.split("\\|");
        if (values.length != 2) {
            throw new IOException("Réponse inattendue des compteurs réseau Windows : " + output);
        }
        try {
            return new Snapshot(Long.parseLong(values[0].trim()), Long.parseLong(values[1].trim()));
        } catch (NumberFormatException e) {
            throw new IOException("Les compteurs réseau Windows ne sont pas numériques : " + output, e);
        }
    }

    private static long nonNegativeDelta(long current, long previous) {
        // Une interface peut être réinitialisée : on recommence alors la mesure à zéro.
        return current >= previous ? current - previous : 0;
    }

    private record Snapshot(long receivedBytes, long sentBytes) { }
}
