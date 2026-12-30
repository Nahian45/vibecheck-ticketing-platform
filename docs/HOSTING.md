# Putting VibeCheck online (Railway)

GitHub stores the code. Railway runs it, together with a MySQL database.
A new Railway account gets a 30-day trial with $5 of credit and needs no card. When either runs out, the site stops.

## Steps

1. Push the project to a **private** GitHub repository.
2. Go to https://railway.com, sign in with GitHub, and give Railway access to that repository only.
3. Create a new project and choose **Deploy from GitHub repo**. Railway finds the `Dockerfile` by itself.
   The first deployment fails until steps 4 and 5 are done. That is expected.
4. In the same project, click **+ New**, then add a **MySQL** database. Keep its name as `MySQL`.
5. Open the VibeCheck service, go to **Variables**, open the **Raw Editor**, and paste this.
   Replace the last value with a password of your own:
   ```
   MYSQLHOST=${{MySQL.MYSQLHOST}}
   MYSQLPORT=${{MySQL.MYSQLPORT}}
   MYSQLDATABASE=${{MySQL.MYSQLDATABASE}}
   MYSQLUSER=${{MySQL.MYSQLUSER}}
   MYSQLPASSWORD=${{MySQL.MYSQLPASSWORD}}
   DEMO_PASSWORD=choose-your-own
   ```
6. Deploy the changes and wait until the deployment shows as active.
7. In the service's **Settings**, under **Networking**, click **Generate Domain**. That is the public link.

The first start creates the tables and the demo data. The demo accounts are the ones in the [README](../README.md),
but online they use your `DEMO_PASSWORD`. Set it before the first successful start: changing it later has no effect
on accounts that already exist.

## Good to know

- Railway deploys again after each push to `main`.
- Anyone with the link can register and use the site. Payments are simulated, so nobody can be charged.
- To take the site down, remove the domain or delete the Railway project.
