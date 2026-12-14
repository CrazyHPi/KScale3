"""Offline discovery tests. Run from the repository root with python -m unittest doc.test_scale3."""

import asyncio
import io
import unittest
from contextlib import redirect_stdout
from types import SimpleNamespace
from unittest.mock import AsyncMock, patch

from bleak.backends.device import BLEDevice

from doc import scale3

MAC = "AA:BB:CC:DD:EE:FF"
NAME = "HUAWEI Scale 3-000"
DATA = {0xEEFF: bytes.fromhex("DD CC BB AA")}
SCALE = BLEDevice("00000000-0000-0000-0000-000000000001", None, None)
OTHER = BLEDevice("00000000-0000-0000-0000-000000000002", None, None)


def report(device=SCALE, name=None, data=None):
    return device, SimpleNamespace(local_name=name, manufacturer_data=data or {})


class DiscoveryTest(unittest.IsolatedAsyncioTestCase):
    def setUp(self):
        self.enterContext(redirect_stdout(io.StringIO()))
        self.enterContext(patch.object(scale3.sys, "platform", "darwin"))
        self.enterContext(patch.object(scale3, "SCAN_RESPONSE_WAIT", 0.01))
        self.enterContext(patch.object(scale3, "SCAN_TIMEOUT", 0.1))
        self.enterContext(patch.object(scale3, "open", return_value=io.StringIO(), create=True))
        self.input = self.enterContext(patch("builtins.input", side_effect=AssertionError))
        self.driver = scale3.Scale3Driver({"mac": ""})

    def simulate(self, *reports):
        scanner = AsyncMock()

        def create_scanner(detection_callback):
            async def start():
                for device, adv in reports:
                    detection_callback(device, adv)
                    await asyncio.sleep(0)

            scanner.start.side_effect = start
            return scanner

        self.enterContext(patch.object(scale3, "BleakScanner", create_scanner))
        return scanner

    def test_initial_setup_accepts_empty_mac(self):
        self.input.side_effect = ["", "1", "30", "175"]
        self.assertEqual(scale3.prompt_user_profile()["mac"], "")

    def test_mac_format(self):
        self.assertEqual(scale3.scale3_mac_candidate(DATA), MAC)
        self.assertEqual(scale3.scale3_mac_candidate({5: bytes([4, 3, 2, 1])}), "01:02:03:04:00:05")
        for data in ({}, {0: bytes(4)}, {65535: b"\xff" * 4}, {1: bytes(3)}, {1: bytes(5)},
                     {1: bytes(4), 2: bytes(4)}):
            self.assertIsNone(scale3.scale3_mac_candidate(data))

    async def test_split_advertisements_use_uuid_for_connection_and_mac_for_crypto(self):
        for reports in ((report(name=NAME), report(data=DATA)),
                        (report(data=DATA), report(name=NAME))):
            driver = scale3.Scale3Driver({"mac": ""})
            scanner = self.simulate(*reports)
            # Stop at the client boundary without opening a real connection.
            with patch.object(scale3, "BleakClient", side_effect=ConnectionAbortedError) as client:
                with self.assertRaises(ConnectionAbortedError):
                    await driver.run()
                client.assert_called_once_with(SCALE)
            scanner.stop.assert_awaited_once()
            self.assertEqual(driver.config, {"mac": MAC, "ble_id": SCALE.address})
            self.assertEqual(driver.root_key.hex(), "d0d01fae597b65147ee89b03e26dd8ec")

    async def test_name_and_data_from_different_devices_do_not_mix(self):
        self.simulate(report(OTHER, "Other", DATA), report(name=NAME))
        self.input.side_effect = ["invalid", "01-02-03-04-05-06"]
        self.assertIs(await self.driver.scan_for_scale(), SCALE)
        self.assertEqual(self.driver.mac, "01:02:03:04:05:06")

    async def test_saved_mac_skips_another_scale_with_same_name(self):
        driver = scale3.Scale3Driver({"mac": MAC.lower().replace(":", "-")})
        self.simulate(report(OTHER, NAME), report(OTHER, data={1: bytes(4)}),
                      report(name=NAME, data=DATA))
        self.assertIs(await driver.scan_for_scale(), SCALE)
        self.assertEqual(driver.config["mac"], MAC)

    async def test_conflicting_advertisement_cancels_name_only_fallback(self):
        driver = scale3.Scale3Driver({"mac": MAC, "ble_id": SCALE.address})
        self.simulate(report(name=NAME), report(data={1: bytes(4)}))
        self.assertIsNone(await driver.scan_for_scale())
        self.assertEqual(driver.config["mac"], MAC)

    async def test_unverified_model_uses_label_even_with_six_manufacturer_bytes(self):
        self.simulate(report(name="HUAWEI Scale 3 Pro", data=DATA))
        self.input.side_effect = ["01:02:03:04:05:06"]
        self.assertIs(await self.driver.scan_for_scale(), SCALE)
        self.assertEqual(self.driver.mac, "01:02:03:04:05:06")

    async def test_saved_uuid_disambiguates_name_only_reports(self):
        driver = scale3.Scale3Driver({"mac": MAC, "ble_id": SCALE.address})
        self.simulate(report(OTHER, NAME), report(name=NAME))
        self.assertIs(await driver.scan_for_scale(), SCALE)
        self.assertEqual(driver.mac, MAC)

    async def test_ambiguous_name_only_reports_do_not_connect(self):
        self.simulate(report(OTHER, NAME), report(name=NAME))
        self.assertIsNone(await self.driver.scan_for_scale())

    async def test_unrelated_device_times_out_and_scanner_stops(self):
        scanner = self.simulate(report(name="Headphones", data=DATA))
        self.assertIsNone(await self.driver.scan_for_scale())
        scanner.stop.assert_awaited_once()

    async def test_native_mac_on_other_platforms(self):
        device = BLEDevice(MAC.lower(), NAME, None)
        self.simulate(report(device, data={1: bytes(4)}))
        with patch.object(scale3.sys, "platform", "linux"):
            self.assertIs(await self.driver.scan_for_scale(), device)
        self.assertEqual(self.driver.config, {"mac": MAC})
