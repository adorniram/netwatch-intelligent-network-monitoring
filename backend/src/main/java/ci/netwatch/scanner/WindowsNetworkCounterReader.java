package ci.netwatch.scanner;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Lit les compteurs cumulés reçus/envoyés d'une interface Windows. */
public class WindowsNetworkCounterReader {

    public NetworkCounters read(int interfaceIndex) throws IOException, InterruptedException {
        String script = "$ErrorActionPreference='Stop'; "
                + "$adapter=Get-NetAdapter -InterfaceIndex " + interfaceIndex + "; "
                + "$stats=Get-NetAdapterStatistics -Name $adapter.Name; "
                + "[Console]::WriteLine($stats.ReceivedBytes.ToString()+'|'+$stats.SentBytes.ToString())";
        Process process = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive",
                "-Command", script).redirectErrorStream(true).start();

        if (!process.waitFor(5, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("La lecture des compteurs Windows a dépassé cinq secondes.");
        }

        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (process.exitValue() != 0) {
            throw new IOException("Windows n'a pas fourni les compteurs réseau : " + output);
        }

        String[] values = output.split("\\|");
        if (values.length != 2) {
            throw new IOException("Réponse inattendue des compteurs réseau : " + output);
        }
        try {
            return new NetworkCounters(Long.parseLong(values[0].trim()), Long.parseLong(values[1].trim()));
        } catch (NumberFormatException e) {
            throw new IOException("Les compteurs réseau ne sont pas numériques : " + output, e);
        }
    }
}
