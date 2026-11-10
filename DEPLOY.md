cd ~/climbing-logbook
git pull
sudo docker compose -f compose.prod.yaml up -d --build

sudo docker compose -f compose.prod.yaml ps
curl http://localhost:8080/api/v1/health
sudo ss -tulpn
sudo docker stats --no-stream