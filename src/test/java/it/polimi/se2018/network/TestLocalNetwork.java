package it.polimi.se2018.network;

import it.polimi.se2018.network.LocalNetwork.Card;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestLocalNetwork {
    private static final String OFFLINE = "127.0.0.1";
    private static final Card WIFI = card("wireless_32768 Intel(R) Wi-Fi 6E AX211 160MHz", "192.168.1.20");
    private static final Card WSL = card("ethernet_32775 Hyper-V Virtual Ethernet Adapter #2", "172.29.96.1");
    private static final Card DOCKER = card("docker0 docker0", "172.17.0.1");

    private static InetAddress ip(String address) {
        try {
            return InetAddress.getByName(address);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private static Card card(String name, String... addresses) {
        return new Card(name, false, Stream.of(addresses).map(TestLocalNetwork::ip).toList());
    }

    private static void assertChosen(String expected, String onRoute, Card... cards) {
        assertEquals(ip(expected), LocalNetwork.choose(List.of(cards), ip(onRoute)));
    }

    @Test
    void theVirtualCardsAreSkipped() {
        assertChosen("192.168.1.20", "192.168.1.20", WSL, DOCKER, WIFI);
        assertChosen("192.168.1.20", OFFLINE, WSL, DOCKER, WIFI);
    }

    @Test
    void aVpnThatTakesAllTheTrafficIsSkipped() {
        Card vpn = new Card("tun0 tun0", true, List.of(ip("10.8.0.2")));
        assertChosen("192.168.1.20", "10.8.0.2", vpn, WIFI);
    }

    @Test
    void amongTheRealCardsTheOneWithTheRouteWins() {
        assertChosen("10.0.0.5", "10.0.0.5", WIFI, card("eth0 eth0", "10.0.0.5"));
        assertChosen("192.168.1.20", OFFLINE, card("eth0 eth0", "198.51.100.1"), WIFI);
        assertChosen("198.51.100.1", OFFLINE, card("eth0 eth0", "198.51.100.1"));
    }

    @Test
    void aVirtualSwitchCanBeTheOnlyWayOut() {
        assertChosen("192.168.1.30", "192.168.1.30", card("Hyper-V Virtual Ethernet Adapter", "192.168.1.30"), WSL);
    }

    @Test
    void withoutANetworkItStaysOnThisComputer() {
        assertChosen(OFFLINE, OFFLINE);
        assertChosen(OFFLINE, OFFLINE, WSL, DOCKER);
        assertChosen(OFFLINE, OFFLINE, card("eth0 eth0", "169.254.3.4"));
        assertChosen(OFFLINE, "0.0.0.0", card("eth0 eth0"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"docker0", "br-1a2b3c", "veth12", "virbr0", "tun0", "wg0", "utun3", "vEthernet (WSL)",
            "eth5 TAP-Windows Adapter V9", "eth7 VMware Virtual Ethernet Adapter for VMnet8", "Tailscale Tunnel",
            "eth4 VirtualBox Host-Only Ethernet Adapter", "ppp0"})
    void knowsTheVirtualCards(String name) {
        assertTrue(card(name).isVirtual());
    }

    @ParameterizedTest
    @ValueSource(strings = {"eth0 eth0", "en0 en0", "wlp2s0 wlp2s0", "enp3s0 enp3s0", "eth1 Realtek PCIe GbE Family Controller",
            "eth0 Microsoft Hyper-V Network Adapter", "wlan0 Qualcomm Atheros QCA9377"})
    void knowsTheRealCards(String name) {
        assertFalse(card(name).isVirtual());
    }

    @Test
    void readsTheTrueCards() {
        assertTrue(LocalNetwork.isThisComputer(LocalNetwork.address()));
        assertFalse(LocalNetwork.isThisComputer(ip("192.0.2.1")));
        assertFalse(LocalNetwork.computerName().isBlank());
    }
}
