package com.tivipro

import com.tivipro.data.network.CloudflareDns
import com.tivipro.data.network.CloudflareDnsWrapper
import com.tivipro.data.network.Ipv4OnlyDns
import com.tivipro.data.network.NetworkModule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudflareDnsTest {

    @Test
    fun testCloudflareDnsCreation() {
        val dns = CloudflareDns.create()
        assertNotNull(dns)
        assertTrue("CloudflareDns.create() debe retornar una instancia de CloudflareDnsWrapper", dns is CloudflareDnsWrapper)
        assertNotNull("La propiedad doh de CloudflareDnsWrapper no debe ser nula", (dns as CloudflareDnsWrapper).doh)
    }

    @Test
    fun testNetworkModuleOkHttpClientWithDoh() {
        val clientWithDoh = NetworkModule.getOkHttpClient(dohEnabled = true)
        assertNotNull(clientWithDoh)
        assertTrue("getOkHttpClient(dohEnabled = true) debe usar CloudflareDnsWrapper", clientWithDoh.dns is CloudflareDnsWrapper)

        val clientWithoutDoh = NetworkModule.getOkHttpClient(dohEnabled = false)
        assertNotNull(clientWithoutDoh)
        assertEquals("getOkHttpClient(dohEnabled = false) debe usar Ipv4OnlyDns", Ipv4OnlyDns, clientWithoutDoh.dns)
    }

    @Test
    fun testNetworkModulePlayerOkHttpClientWithDoh() {
        val playerWithDoh = NetworkModule.getPlayerOkHttpClient(dohEnabled = true)
        assertNotNull(playerWithDoh)
        assertTrue("getPlayerOkHttpClient(dohEnabled = true) debe usar CloudflareDnsWrapper", playerWithDoh.dns is CloudflareDnsWrapper)

        val playerWithoutDoh = NetworkModule.getPlayerOkHttpClient(dohEnabled = false)
        assertNotNull(playerWithoutDoh)
        assertEquals("getPlayerOkHttpClient(dohEnabled = false) debe usar Ipv4OnlyDns", Ipv4OnlyDns, playerWithoutDoh.dns)
    }

    @Test
    fun testNetworkModuleDohToggle() {
        NetworkModule.setDohEnabled(true)
        assertTrue(NetworkModule.isDohEnabled.value)
        assertTrue("El cliente por defecto debe usar CloudflareDnsWrapper cuando DoH está activado", NetworkModule.getOkHttpClient().dns is CloudflareDnsWrapper)
        assertTrue("El cliente del reproductor debe usar CloudflareDnsWrapper cuando DoH está activado", NetworkModule.getPlayerOkHttpClient().dns is CloudflareDnsWrapper)

        NetworkModule.setDohEnabled(false)
        assertFalse(NetworkModule.isDohEnabled.value)
        assertEquals("El cliente por defecto debe usar Ipv4OnlyDns cuando DoH está desactivado", Ipv4OnlyDns, NetworkModule.getOkHttpClient().dns)
        assertEquals("El cliente del reproductor debe usar Ipv4OnlyDns cuando DoH está desactivado", Ipv4OnlyDns, NetworkModule.getPlayerOkHttpClient().dns)

        // Restaurar estado activado por defecto
        NetworkModule.setDohEnabled(true)
    }
}
