package it.polimi.se2018.network;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The addresses of this computer.
 */
public final class LocalNetwork {
    private static final Pattern VIRTUAL = Pattern.compile("docker|veth|virbr|vbox|virtualbox|vmware|vmnet"
            + "|hyper-v virtual|wsl|vpn|tunnel|wintun|wireguard|nordlynx|tailscale|zerotier|hamachi|anyconnect|fortinet"
            + "|tap-|bluetooth|\\b(br-|utun|tun|tap|wg|zt|ppp|awdl|llw)");
    // reserved for the documentation, so nobody has it: it goes through the default route
    private static final String FAR_ADDRESS = "192.0.2.1";

    private LocalNetwork() {
    }

    /**
     * Network card that is on, with its IPv4 addresses.
     */
    record Card(String name, boolean pointToPoint, List<InetAddress> addresses) {

        /**
         * True for the cards of virtual machines, containers and VPNs, as far as the name tells.
         */
        boolean isVirtual() {
            return pointToPoint || VIRTUAL.matcher(name.toLowerCase(Locale.ROOT)).find();
        }
    }

    /**
     * @return the address to give to the other computers of the local network, the loopback one without a network.
     */
    public static InetAddress address() {
        try {
            return choose(cards(), defaultRouteAddress());
        } catch (SocketException _) {
            return InetAddress.getLoopbackAddress();
        }
    }

    /**
     * @param onRoute address used to go out of the local network, the loopback one if there is no way out.
     */
    static InetAddress choose(List<Card> cards, InetAddress onRoute) {
        List<InetAddress> real = cards.stream().filter(card -> !card.isVirtual())
                .flatMap(card -> card.addresses().stream()).filter(LocalNetwork::isUsable).toList();
        if (real.contains(onRoute)) return onRoute;
        return real.stream().filter(InetAddress::isSiteLocalAddress).findFirst()
                .or(() -> real.stream().findFirst())
                // a virtual switch can take the place of the real card
                .orElse(cards.stream().anyMatch(card -> card.addresses().contains(onRoute)) && isUsable(onRoute)
                        ? onRoute : InetAddress.getLoopbackAddress());
    }

    private static boolean isUsable(InetAddress address) {
        return !address.isLoopbackAddress() && !address.isLinkLocalAddress() && !address.isAnyLocalAddress();
    }

    private static List<Card> cards() throws SocketException {
        List<Card> cards = new ArrayList<>();
        for (NetworkInterface card : activeInterfaces()) {
            List<InetAddress> addresses = card.inetAddresses().filter(Inet4Address.class::isInstance).toList();
            cards.add(new Card(card.getName() + " " + card.getDisplayName(), card.isPointToPoint(), addresses));
        }
        return cards;
    }

    private static List<NetworkInterface> activeInterfaces() throws SocketException {
        List<NetworkInterface> active = new ArrayList<>();
        for (NetworkInterface card : NetworkInterface.networkInterfaces().toList()) {
            if (card.isUp() && !card.isLoopback()) active.add(card);
        }
        return active;
    }

    /**
     * Connecting a UDP socket sends nothing, it only makes the system choose the way.
     */
    private static InetAddress defaultRouteAddress() {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress(FAR_ADDRESS, 9));
            return socket.getLocalAddress();
        } catch (IOException _) {
            return InetAddress.getLoopbackAddress();
        }
    }

    /**
     * @return one address for each network of this computer, that reaches everyone there.
     */
    public static List<InetAddress> broadcastAddresses() {
        try {
            return activeInterfaces().stream().flatMap(card -> card.getInterfaceAddresses().stream())
                    .map(InterfaceAddress::getBroadcast).filter(Objects::nonNull).distinct().toList();
        } catch (SocketException _) {
            return List.of();
        }
    }

    public static boolean isThisComputer(InetAddress address) {
        try {
            return address.isLoopbackAddress() || NetworkInterface.getByInetAddress(address) != null;
        } catch (SocketException _) {
            return false;
        }
    }

    /**
     * @return the name of this computer, without the domain.
     */
    public static String computerName() {
        String name = System.getenv("COMPUTERNAME");
        try {
            if (name == null) name = InetAddress.getLocalHost().getHostName();
        } catch (IOException _) {
            name = "Server";
        }
        return name.replaceFirst("(?<=.)\\..*", "");
    }
}
