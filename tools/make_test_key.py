"""Make the debug-only test signing key for Gawah (run once).

The key is committed to the repo on purpose so that every CI build is signed
the same way and updates install over the old version. It is a TEST key only.
Never use it for a store release.

Usage:  python tools/make_test_key.py
Writes: keystore/gawah-test.p12  (PKCS12, alias "gawahtest")
"""
import datetime
import pathlib
import sys

from cryptography import x509
from cryptography.hazmat.primitives import hashes, serialization
from cryptography.hazmat.primitives.asymmetric import rsa
from cryptography.hazmat.primitives.serialization import pkcs12
from cryptography.x509.oid import NameOID

# Not a secret: this password only protects a public, debug-only test key.
PASSWORD = b"gawah-test-only"
ALIAS = b"gawahtest"
OUT = pathlib.Path(__file__).resolve().parent.parent / "keystore" / "gawah-test.p12"

if OUT.exists():
    sys.exit(f"{OUT} already exists. Do not replace it: updates would stop installing.")

key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
name = x509.Name([
    x509.NameAttribute(NameOID.COMMON_NAME, "Gawah test key, debug only"),
    x509.NameAttribute(NameOID.ORGANIZATION_NAME, "Gawah"),
])
now = datetime.datetime.now(datetime.timezone.utc)
cert = (
    x509.CertificateBuilder()
    .subject_name(name)
    .issuer_name(name)
    .public_key(key.public_key())
    .serial_number(x509.random_serial_number())
    .not_valid_before(now - datetime.timedelta(days=1))
    .not_valid_after(now + datetime.timedelta(days=365 * 30))
    .sign(key, hashes.SHA256())
)
enc = (
    serialization.PrivateFormat.PKCS12.encryption_builder()
    .kdf_rounds(50000)
    .key_cert_algorithm(pkcs12.PBES.PBESv2SHA256AndAES256CBC)
    .hmac_hash(hashes.SHA256())
    .build(PASSWORD)
)
OUT.parent.mkdir(exist_ok=True)
OUT.write_bytes(pkcs12.serialize_key_and_certificates(ALIAS, key, cert, None, enc))
print("wrote", OUT)
