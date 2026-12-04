"""Reconstitue le JAR vérifié, sans téléchargement, Java ni dépendance tierce."""
from pathlib import Path
import hashlib, sys
root=Path(__file__).resolve().parent
target=root/'Nexus-FIT4-R2-1.21.11.jar'
try:
    data=b''.join((root/'paquet'/('Nexus.part%02d'%i)).read_bytes() for i in range(1,5))
    expected='ec115155e7f09ab2341179dfae06dd7abb273623fc1108c4c1c5f8c6894db3b4'
    if hashlib.sha256(data).hexdigest()!=expected:raise ValueError('Empreinte SHA-256 incorrecte.')
    if target.exists():
        if hashlib.sha256(target.read_bytes()).hexdigest()!=expected:raise FileExistsError(target)
    else:
        with target.open('xb') as f:f.write(data)
    print('JAR vérifié :',target)
except (OSError,ValueError) as e:
    sys.exit(str(e))
