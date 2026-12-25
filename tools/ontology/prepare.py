"""Plan een proef via de lokale REST API. De verwerking blijft gepauzeerd."""
import argparse
import os
import urllib.request
from decimal import Decimal


if __name__=='__main__':
    args = argparse.ArgumentParser()
    args.add_argument('--approved',action='store_true',required=True)
    args.add_argument('--usd',type=Decimal,required=True)
    args.add_argument('--size',type=int,default=100)
    args.add_argument('--interval',type=int,default=100)
    options = args.parse_args()
    port = int(os.getenv('HKH_PORT','8097'))
    url = f'http://127.0.0.1:{port}/api/ontology/prepare'
    data = f'{{"budgetUsd":{options.usd},"size":{options.size},"interval":{options.interval}}}'
    headers = {'Content-Type':'application/json','X-HKH':'local'}
    with urllib.request.urlopen(urllib.request.Request(url,data.encode(),headers)) as response:
        print(response.read().decode())
