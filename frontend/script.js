
const API_BASE_URL = "https://ev-charging-system-spl4.onrender.com";

// Display current date in Malaysia time
document.getElementById("current-date").textContent =
    new Date().toLocaleDateString("en-MY", {
        timeZone: "Asia/Kuala_Lumpur",
        day: "numeric",
        month: "short",
        year: "numeric"
    });



let isDashboardLoading = false;

// Load dashboard data from Java backend
async function loadDashboardData() {

    if (isDashboardLoading) {
        return;
    }

    isDashboardLoading = true;

    try {

        const response = await fetch(
            `${API_BASE_URL}/api/dashboard`
        );

        if (!response.ok) {
            throw new Error("Failed to load dashboard");
        }

        const data = await response.json();


        // Update dashboard statistics
        document.getElementById("total-vehicles").textContent =
            data.totalVehicles;

        document.getElementById("available-ports").textContent =
            data.availablePorts;

        document.getElementById("active-sessions").textContent =
            data.activeSessions;

        document.getElementById("waiting-vehicles").textContent =
            data.waitingVehicles;

        displayChargingPorts(data.ports || []);
        displayWaitingQueue(data.waitingQueue || []);
        displayActivities(data.activities || []);

        // Hide loading screen after dashboard data is loaded
        const loadingScreen = document.getElementById("loading-screen");

        if (loadingScreen) {
            loadingScreen.classList.add("hidden");
        }

    } catch (error) {

        console.error("Dashboard error:", error);

        const loadingTitle = document.getElementById("loading-title");
        const loadingMessage = document.getElementById("loading-message");

        if (loadingTitle && loadingMessage) {
            loadingTitle.textContent = "Connecting to Server...";
            loadingMessage.textContent =
                "The server is taking longer than expected. Please wait while we try again.";
        }

    } finally {

        isDashboardLoading = false;

    }

}


// Display charging ports
function displayChargingPorts(ports) {

    const container = document.getElementById("port-grid");

    if (!container) return;

    container.innerHTML = "";

    ports.forEach(port => {

        const isCharging = port.portStatus === "Charging";

        const card = document.createElement("div");

        card.className = "port-card";

        card.innerHTML = `
            <div class="port-heading">

                <span class="port-number">
                    PORT ${String(port.portId).padStart(2, "0")}
                </span>

                <span class="status ${isCharging ? "charging" : "available"}">
                    ${port.portStatus}
                </span>

            </div>

            ${
            isCharging
                ? `
                        <div class="port-vehicle">
                            <strong>${port.vehicleId || "Unknown Vehicle"}</strong>
                            <span>${port.chargingType || "Standard"} Charging</span>
                        </div>

                        <div class="progress-info">
                            <span>Charging Progress</span>
                            <strong>${port.chargingProgress}%</strong>
                        </div>

                        <div class="progress-bar">
                            <div class="progress-fill"
                                style="width: ${port.chargingProgress}%">
                            </div>
                        </div>
                    `
                : `
                        <div class="available-content">

                            <div class="available-icon">
                                <i data-lucide="plug"></i>
                            </div>

                            <strong>Ready for Charging</strong>

                            <span>${port.chargingType || "Standard"} Port</span>

                        </div>
                    `
        }
        `;

        container.appendChild(card);

    });

    if (window.lucide) {
        lucide.createIcons();
    }

}


// Display waiting queue
function displayWaitingQueue(queue) {

    const container = document.getElementById("queue-list");
    const count = document.getElementById("queue-count");

    if (!container) return;

    container.innerHTML = "";

    if (count) {
        count.textContent = `${queue.length} Vehicles`;
    }

    if (queue.length === 0) {

        container.innerHTML = "<p>No vehicles waiting.</p>";

        return;
    }

    queue.forEach(vehicle => {

        const item = document.createElement("div");

        item.className = "queue-item";

        item.innerHTML = `
            <div class="queue-position">
                ${vehicle.queuePosition}
            </div>

            <div class="queue-details">

                <strong>${vehicle.vehicleId}</strong>

                <span>
                    ${vehicle.vehicleType || "Electric Vehicle"}
                </span>

                <span>
                    ${vehicle.chargingType || "Standard"} Charging
                </span>

            </div>

            <div class="queue-waiting">
                Waiting
            </div>
        `;

        container.appendChild(item);

    });

}


// Display station activities

let showAllActivities = false;
let allActivities = [];
let activityFilter = "all";

// Display station activities
function displayActivities(activities) {

    const container = document.getElementById("activity-list");
    const viewAllButton = document.getElementById("view-all-activities");

    if (!container) return;

    allActivities = activities;

    container.innerHTML = "";

    if (viewAllButton) {
        viewAllButton.style.display = "inline-block";
    }

    // Filter activities based on selected status
    const filteredActivities = activityFilter === "all"
        ? allActivities
        : allActivities.filter(activity =>
            activity.activityType === activityFilter
        );

    if (filteredActivities.length === 0) {

        container.innerHTML = "<p>No activities found for this status.</p>";

        if (viewAllButton) {
            viewAllButton.style.display = "none";
        }

        return;
    }

    // Display first 10 or all filtered activities
    const displayedActivities = showAllActivities
        ? filteredActivities
        : filteredActivities.slice(0, 10);

    displayedActivities.forEach(activity => {

        const item = document.createElement("div");

        item.className = "activity-item";

        let icon = "activity";
        let statusClass = "info";

        if (activity.activityType === "CHARGING_STARTED") {
            icon = "battery-charging";
            statusClass = "started";

        } else if (activity.activityType === "QUEUE_JOINED") {
            icon = "clock";
            statusClass = "waiting";

        } else if (activity.activityType === "COMPLETED") {
            icon = "check-circle";
            statusClass = "completed";
        }

        const activityTime = new Date(
            activity.createdAt.replace(" ", "T") + "+08:00"
        );

        const timeText = activityTime.toLocaleTimeString("en-MY", {
            hour: "2-digit",
            minute: "2-digit",
            timeZone: "Asia/Kuala_Lumpur"
        });

        item.innerHTML = `
            <div class="activity-icon ${statusClass}">
                <i data-lucide="${icon}"></i>
            </div>

            <div class="activity-details">
                <strong>${activity.description}</strong>
                <p>${activity.vehicleId}</p>
            </div>

            <span class="activity-time">${timeText}</span>
        `;

        container.appendChild(item);

    });

    // Update View All button
    if (viewAllButton) {

        if (filteredActivities.length <= 10) {
            viewAllButton.style.display = "none";

        } else {
            viewAllButton.style.display = "inline-block";

            viewAllButton.textContent = showAllActivities
                ? "Show Less"
                : "View All";
        }
    }

    if (window.lucide) {
        lucide.createIcons();
    }
}

// Filter dropdown
document.getElementById("activity-filter").addEventListener(
    "change",
    function() {

        activityFilter = this.value;

        showAllActivities = false;

        displayActivities(allActivities);

    }
);

// View All activities button
document.getElementById("view-all-activities").addEventListener(
    "click",
    function() {

        showAllActivities = !showAllActivities;

        displayActivities(allActivities);

    }
);



// Submit new charging request
document.getElementById("request-form").addEventListener(
    "submit",
    async function(event) {

        event.preventDefault();

        const vehicleId = document
            .getElementById("vehicle-id")
            .value.trim();

        const chargingType = document
            .getElementById("charging-type")
            .value;

        const submitButton = this.querySelector(
            'button[type="submit"]'
        );

        if (submitButton) {

            submitButton.disabled = true;

            submitButton.textContent = "Submitting...";

        }

        try {

            const response = await fetch(
                `${API_BASE_URL}/api/requests`,
                {
                    method: "POST",

                    headers: {
                        "Content-Type": "application/json"
                    },

                    body: JSON.stringify({
                        vehicleId: vehicleId,
                        chargingType: chargingType
                    })
                }
            );

            const result = await response.json();

            if (!response.ok) {

                alert(result.error || "Unable to submit request.");

                return;
            }

            alert(result.message);

            document.getElementById("request-form").reset();

            await loadDashboardData();

        } catch (error) {

            console.error("Request error:", error);

            alert("Unable to connect to the charging server.");

        } finally {

            if (submitButton) {

                submitButton.disabled = false;

                submitButton.innerHTML =
                    '<i data-lucide="plus"></i> Submit Request';

                if (window.lucide) {
                    lucide.createIcons();
                }

            }

        }

    }
);


// Initial dashboard loading
loadDashboardData();


// Refresh dashboard every 3 seconds
setInterval(loadDashboardData, 3000);


// Initialize Lucide icons
if (window.lucide) {
    lucide.createIcons();
}


// SIDEBAR NAVIGATION

const menuLinks = document.querySelectorAll(".menu-link");

const navigationSections = [
    document.getElementById("dashboard"),
    document.getElementById("charging-ports"),
    document.getElementById("waiting-queue"),
    document.getElementById("activities")
];

// Highlight the selected sidebar menu
function updateActiveMenu() {

    const scrollPosition = window.scrollY + 180;

    let currentSection = "dashboard";

    navigationSections.forEach(section => {

        if (section && section.offsetTop <= scrollPosition) {
            currentSection = section.id;
        }

    });

    menuLinks.forEach(link => {

        link.classList.remove("active");

        if (link.getAttribute("href") === `#${currentSection}`) {
            link.classList.add("active");
        }

    });

}

// Update menu when user scrolls
window.addEventListener("scroll", updateActiveMenu);

// Update menu when user clicks a navigation link
menuLinks.forEach(link => {

    link.addEventListener("click", function() {

        menuLinks.forEach(item => {
            item.classList.remove("active");
        });

        this.classList.add("active");

    });

});

// Set the correct active menu when page loads
updateActiveMenu();

