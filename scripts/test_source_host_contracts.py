from __future__ import annotations

import copy
import hashlib
import json
import re
from pathlib import Path
import tempfile
import unittest

from release_catalog import load_catalog
from source_host_contracts import DEFAULT_CATALOG_PATH, audit, load_contract, network_policy, policy_sha256


ROOT = Path(__file__).resolve().parents[1]


def canonical_policy(source: dict) -> str:
    policy = {
        "exactHosts": source["exactHosts"],
        "operations": [{
            "name": "source_read",
            "methods": ["GET", "HEAD"],
            "pathPrefixes": ["/"],
            "credentialed": True,
        }],
        "namedCapabilities": source["namedCapabilities"],
    }
    return hashlib.sha256(
        json.dumps(policy, sort_keys=True, separators=(",", ":")).encode("utf-8"),
    ).hexdigest()


class SourceHostContractTest(unittest.TestCase):
    def setUp(self) -> None:
        self.contract = load_contract(catalog_path=DEFAULT_CATALOG_PATH)

    def findings(self, contract=None):
        return {(item.source_id, item.code): item.hosts for item in audit(contract or self.contract)}

    def write_contract(self, value: dict) -> Path:
        payload = {key: item for key, item in value.items() if not key.startswith("_")}
        handle = tempfile.NamedTemporaryFile(
            mode="w", suffix=".json", dir=ROOT, delete=False, encoding="utf-8",
        )
        with handle:
            json.dump(payload, handle)
        self.addCleanup(Path(handle.name).unlink)
        return Path(handle.name)

    def write_catalog(self, value: dict) -> Path:
        payload = {key: item for key, item in value.items() if not key.startswith("_")}
        handle = tempfile.NamedTemporaryFile(
            mode="w", suffix=".json", dir=ROOT, delete=False, encoding="utf-8",
        )
        with handle:
            json.dump(payload, handle)
        self.addCleanup(Path(handle.name).unlink)
        return Path(handle.name)

    def test_inventory_covers_all_fourteen_catalog_sources(self) -> None:
        self.assertEqual(14, len(self.contract["sources"]))
        self.assertEqual(
            set(self.contract["_catalogSources"]),
            {source["id"] for source in self.contract["sources"]},
        )

    def test_source_ids_are_bound_to_their_reviewed_request_hosts(self) -> None:
        catalog = self.contract["_catalogSources"]
        self.assertEqual(
            ["eyny.com", "www.eyny.com", "www51.eyny.com", "www52.eyny.com", "www53.eyny.com", "www54.eyny.com"],
            catalog["com.twkevinzhang.eyny"]["exactHosts"],
        )
        eyny = next(source for source in self.contract["sources"] if source["id"] == "com.twkevinzhang.eyny")
        self.assertEqual(
            "50b0cfb205cbd9e658e176a91e5ba92ea4abd97a088427e5d1db0f1300efdf51",
            policy_sha256(eyny),
        )
        self.assertEqual(
            [
                "fenrisulfr.org", "gaia.komica1.org", "gita.komica1.org", "iris.komica1.org",
                "komica.dbfoxtw.me", "msgirls.boguspix.com", "pixmicat.alica.idv.tw",
                "sister.boguspix.com", "storysol.boguspix.com", "travel.voidfactory.com",
                "www.karlsland.net",
            ],
            catalog["com.twkevinzhang.komica.sora"]["exactHosts"],
        )
        self.assertEqual(
            ["2cat.org", "2cat.uk"],
            catalog["com.twkevinzhang.komica2.sora"]["exactHosts"],
        )
        self.assertEqual(
            ["hacker-news.firebaseio.com"],
            catalog["com.twkevinzhang.newshub.extension.hackernews"]["exactHosts"],
        )

    def test_gamer_old_policy_fails_and_new_policy_covers_board_api(self) -> None:
        current = self.findings()
        gamer_key = ("com.twkevinzhang.newshub.extension.gamer", "REQUEST_HOST_NOT_SIGNED")
        self.assertNotIn(gamer_key, current)

        old = copy.deepcopy(self.contract)
        old["_catalogSources"]["com.twkevinzhang.newshub.extension.gamer"]["exactHosts"] = [
            "forum.gamer.com.tw",
        ]
        self.assertEqual(("api.gamer.com.tw",), self.findings(old)[gamer_key])

    def test_retired_http_boards_leave_no_policy_findings(self) -> None:
        findings = self.findings()
        self.assertEqual({}, findings)

    def test_sora_image_cdn_is_authorized_only_for_resources(self) -> None:
        sora = next(source for source in self.contract["sources"]
                    if source["id"] == "com.twkevinzhang.komica.sora")
        policy = network_policy(sora)
        host = "gita-pix.komica1.org"
        self.assertIn(host, policy["resource"]["exactHosts"])
        for rule in policy["request"]["rules"]:
            self.assertNotIn(host, rule["exactHosts"])
        self.assertNotIn(host, policy["auth"]["exactHosts"])
        self.assertNotIn(host, policy["external"]["exactHosts"])
        self.assertEqual(self.contract["_catalogSources"][sora["id"]]["policyHash"],
                         policy_sha256(sora))

    def test_komica2_sora_image_hosts_are_authorized_only_for_resources(self) -> None:
        sora = next(source for source in self.contract["sources"]
                    if source["id"] == "com.twkevinzhang.komica2.sora")
        policy = network_policy(sora)
        host = "p.2nyan.org"
        self.assertIn(host, policy["resource"]["exactHosts"])
        for rule in policy["request"]["rules"]:
            self.assertNotIn(host, rule["exactHosts"])
        self.assertNotIn(host, policy["auth"]["exactHosts"])
        self.assertNotIn(host, policy["external"]["exactHosts"])
        self.assertEqual(self.contract["_catalogSources"][sora["id"]]["policyHash"],
                         policy_sha256(sora))

    def test_komica2_twocat_image_host_requests_only_gated_video_viewers(self) -> None:
        twocat = next(source for source in self.contract["sources"]
                      if source["id"] == "com.twkevinzhang.komica2.twocat")
        policy = network_policy(twocat)
        self.assertIn("img.2cat.uk", policy["resource"]["exactHosts"])
        image_rules = [rule for rule in policy["request"]["rules"] if "img.2cat.uk" in rule["exactHosts"]]
        self.assertEqual(1, len(image_rules))
        self.assertEqual(["img.2cat.uk"], image_rules[0]["exactHosts"])
        operation = image_rules[0]["operation"]
        self.assertEqual(["GET"], operation["methods"])
        self.assertFalse(operation["credentialed"])
        self.assertTrue(all(re.fullmatch(r"/[a-z]+/src/", prefix) for prefix in operation["pathPrefixes"]))
        self.assertNotIn("img.2cat.uk", policy["auth"]["exactHosts"])
        self.assertNotIn("img.2cat.uk", policy["external"]["exactHosts"])
        self.assertEqual(self.contract["_catalogSources"][twocat["id"]]["policyHash"],
                         policy_sha256(twocat))

    def test_ptt_image_hosts_are_authorized_only_for_resources(self) -> None:
        ptt = next(source for source in self.contract["sources"]
                   if source["id"] == "com.twkevinzhang.newshub.extension.ptt")
        policy = network_policy(ptt)
        for host in ("i.mopix.cc", "i.meee.com.tw", "i.urusai.cc", "pbs.twimg.com"):
            self.assertIn(host, policy["resource"]["exactHosts"])
            for rule in policy["request"]["rules"]:
                self.assertNotIn(host, rule["exactHosts"])
            self.assertNotIn(host, policy["auth"]["exactHosts"])
            self.assertNotIn(host, policy["external"]["exactHosts"])
        self.assertEqual(self.contract["_catalogSources"][ptt["id"]]["policyHash"],
                         policy_sha256(ptt))

    def test_resource_or_external_literal_never_becomes_request_authority(self) -> None:
        changed = copy.deepcopy(self.contract)
        gamer = next(
            item for item in changed["sources"]
            if item["id"] == "com.twkevinzhang.newshub.extension.gamer"
        )
        gamer["surfaces"]["external"]["exactHttpsHosts"].append("unreviewed.example")
        self.assertNotIn(
            (gamer["id"], "REQUEST_HOST_NOT_SIGNED"),
            self.findings(changed),
        )
        self.assertNotIn(
            "unreviewed.example",
            changed["_catalogSources"][gamer["id"]]["exactHosts"],
        )

    def test_contract_rejects_wildcard_and_post(self) -> None:
        for field, value, message in (
            ("exactHttpsHosts", ["*.example.com"], "exact lowercase DNS hosts"),
            ("methods", ["POST"], "only GET and HEAD"),
        ):
            invalid = copy.deepcopy(self.contract)
            request = invalid["sources"][0]["surfaces"]["request"]
            if field == "methods":
                request["rules"][0][field] = value
            else:
                request[field] = value
            with self.subTest(field=field):
                with self.assertRaisesRegex(ValueError, message):
                    load_contract(self.write_contract(invalid))

    def test_catalog_rejects_unknown_capability_and_hash_mismatch(self) -> None:
        for mutation, message in (
            ("unknown-capability", "unknown namedCapabilities"),
            ("hash-mismatch", "policyHash mismatch"),
        ):
            catalog = load_catalog()
            source = catalog["releases"][0]["sources"][0]
            if mutation == "unknown-capability":
                source["namedCapabilities"] = sorted(source["namedCapabilities"] + ["raw_socket"])
                source["policyHash"] = policy_sha256(self.contract["sources"][0])
            else:
                source["policyHash"] = "00" * 32
            with self.subTest(mutation=mutation):
                with self.assertRaisesRegex(ValueError, message):
                    load_catalog(self.write_catalog(catalog))


if __name__ == "__main__":
    unittest.main()
