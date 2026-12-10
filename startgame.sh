#!/bin/bash
read -r -p "Enter username: " fullname
read -r -p "Enter server IP: " ip
read -r -p "Select map (1=classic, 2=icefield, 3=ruins): " map_choice

case "$map_choice" in
    2|icefield) map="icefield" ;;
    3|ruins) map="ruins" ;;
    1|classic|"") map="classic" ;;
    *)
        echo "Invalid choice; using classic."
        map="classic"
        ;;
esac

java "-Dgame.map=$map" -cp target/dots-game.jar client.Client "$fullname" "ws://$ip:8887"

