#!/bin/bash
fullname=""
read -p "Enter username: " fullname
ip=""
read -p "Enter server IP: " ip

java -cp target/dots-game.jar client.Client $fullname ws://$ip:8887


